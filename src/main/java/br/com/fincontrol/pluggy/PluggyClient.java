package br.com.fincontrol.pluggy;

import br.com.fincontrol.account.AccountType;
import br.com.fincontrol.investment.InvestmentRequest;
import br.com.fincontrol.investment.InvestmentType;
import br.com.fincontrol.transaction.TransactionType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

@Component
public class PluggyClient {
    private final ObjectMapper mapper;
    private final PluggyProperties properties;
    private final HttpClient http;
    private final URI base;

    @Autowired
    public PluggyClient(ObjectMapper mapper, PluggyProperties properties) {
        this(mapper, properties, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER).build(), URI.create("https://api.pluggy.ai"));
    }

    // Package-private endpoint injection is only used by the local HTTP contract tests.
    PluggyClient(ObjectMapper mapper, PluggyProperties properties, HttpClient http, URI base) {
        this.mapper = mapper;
        this.properties = properties;
        this.http = http;
        this.base = base;
    }

    public PluggySnapshot fetchSnapshot() {
        if (!properties.configured()) throw new IllegalArgumentException("Configure o Meu Pluggy no servidor antes de sincronizar.");
        List<String> items = properties.itemIds();
        String body = mapper.writeValueAsString(Map.of("clientId", properties.clientId(), "clientSecret", properties.clientSecret()));
        String key = send("/auth", null, body).path("apiKey").asString("");
        if (key.isBlank()) throw new IllegalStateException("A Pluggy não retornou uma chave de acesso válida.");
        List<PluggySnapshot.BankAccount> accounts = new ArrayList<>();
        List<PluggySnapshot.CreditCardData> creditCards = new ArrayList<>();
        List<PluggySnapshot.Position> investments = new ArrayList<>();
        List<String> completeInvestmentItems = new ArrayList<>();
        Set<String> warnings = new LinkedHashSet<>();
        LocalDate historyStart = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusMonths(12);
        for (String itemId : items) {
            JsonNode item = send("/items/" + itemId, key, null);
            if (item.path("connector").path("id").asInt(0) != 200) {
                throw new IllegalArgumentException("Use apenas conexões do conector MeuPluggy (200) autorizadas na aplicação de desenvolvimento.");
            }
            if (!"UPDATED".equals(item.path("status").asString(""))) {
                throw new IllegalStateException("Uma conexão ainda não está atualizada. Confira o consentimento e o status no Meu Pluggy antes de tentar novamente.");
            }
            String institution = item.path("connector").path("name").asString("Meu Pluggy");
            for (JsonNode account : results(send("/accounts?itemId=" + itemId, key, null))) {
                if (!"BRL".equals(account.path("currencyCode").asString(""))) {
                    warnings.add("Contas e cartões em moeda diferente de BRL não foram importados.");
                    continue;
                }
                String accountId = requiredId(account);
                String accountType = account.path("type").asString("");
                if ("BANK".equals(accountType)) {
                    String subtype = account.path("subtype").asString("");
                    if (!"CHECKING_ACCOUNT".equals(subtype)) {
                        warnings.add("Uma conta que não é conta corrente foi ignorada.");
                        continue;
                    }
                    AccountType type = AccountType.CHECKING;
                    accounts.add(new PluggySnapshot.BankAccount(accountId, text(account, "name", "Conta", 100),
                            limit(institution, 100), type, requiredMoney(account, "balance"),
                            movements(accountId, key, historyStart, warnings)));
                } else if ("CREDIT".equals(accountType)) {
                    if (!"CREDIT_CARD".equals(account.path("subtype").asString(""))) {
                        warnings.add("Uma conta de crédito que não é cartão foi ignorada.");
                        continue;
                    }
                    // Purchases come from /v2/transactions and carry the id of the bill they belong to
                    // (creditCardMetadata.billId); /bills/{id}/transactions answers 403 for Meu Pluggy.
                    List<CardTransaction> purchases = cardTransactions(accountId, key, historyStart, warnings);
                    List<PluggySnapshot.CardBill> bills = cardBills(accountId, key, purchases, warnings);
                    creditCards.add(new PluggySnapshot.CreditCardData(accountId, itemId,
                            text(account, "name", "Cartão", 100), limit(institution, 100),
                            Optional.ofNullable(optionalMoney(account.path("creditData"), "creditLimit")).orElse(BigDecimal.ZERO),
                            requiredMoney(account, "balance").abs(),
                            optionalMoney(account.path("creditData"), "availableCreditLimit"),
                            cardCharges(purchases, bills), bills, sourceUpdatedAt(item)));
                }
            }
            boolean supportsInvestments = false;
            for (JsonNode product : item.path("connector").path("products")) {
                if ("INVESTMENTS".equals(product.asString())) supportsInvestments = true;
            }
            if (supportsInvestments) {
                investments.addAll(positions(itemId, key, institution, warnings));
                completeInvestmentItems.add(itemId);
            } else {
                warnings.add("Uma conexão não disponibiliza investimentos; suas posições já salvas foram preservadas.");
            }
        }
        return new PluggySnapshot(accounts, creditCards, investments, completeInvestmentItems,
                List.copyOf(warnings), historyStart);
    }

    /** A card purchase with the bill id and forecast reported by the institution, when there is one. */
    record CardTransaction(PluggySnapshot.CardCharge charge, String billId, String forecast) { }

    private List<PluggySnapshot.CardBill> cardBills(String accountId, String key, List<CardTransaction> purchases,
                                                    Set<String> warnings) {
        List<PluggySnapshot.CardBill> bills = new ArrayList<>();
        for (int page = 1; page <= 1000; page++) {
            JsonNode response = send("/bills?accountId=" + accountId + "&pageSize=500&page=" + page, key, null);
            List<JsonNode> rows = results(response);
            for (JsonNode bill : rows) {
                if (!"BRL".equals(bill.path("totalAmountCurrencyCode").asString(""))) {
                    warnings.add("Uma fatura em moeda diferente de BRL não foi importada.");
                    continue;
                }
                String billId = requiredId(bill);
                LocalDate dueDate = calendarDate(bill.path("dueDate").asString(""));
                // The bill's month is the month it closes. Some institutions omit the closing date; the last
                // purchase of the bill is then the closest real reference (never after the due date).
                String closing = bill.path("billClosingDate").asString("");
                boolean estimated = closing.isBlank();
                LocalDate closingDate = !estimated ? calendarDate(closing) : purchases.stream()
                        .filter(purchase -> billId.equals(purchase.billId()))
                        .map(purchase -> purchase.charge().purchaseDate())
                        .filter(purchase -> !purchase.isAfter(dueDate))
                        .max(LocalDate::compareTo).orElse(dueDate.minusDays(7));
                bills.add(new PluggySnapshot.CardBill(billId, dueDate, closingDate, estimated,
                        requiredMoney(bill, "totalAmount").max(BigDecimal.ZERO)));
            }
            int totalPages = response.path("totalPages").asInt(0);
            if ((totalPages > 0 && page >= totalPages) || (totalPages == 0 && rows.size() < 500)) return bills;
        }
        throw new IllegalStateException("A sincronização de faturas excedeu o limite de páginas.");
    }

    private List<CardTransaction> cardTransactions(String accountId, String key, LocalDate start, Set<String> warnings) {
        Map<String, CardTransaction> purchases = new LinkedHashMap<>();
        String path = "/v2/transactions?accountId=" + accountId + "&dateFrom=" + start;
        Set<String> cursors = new HashSet<>();
        for (int page = 0; page < 1000; page++) {
            JsonNode response = send(path, key, null);
            for (JsonNode transaction : results(response)) {
                PluggySnapshot.CardCharge charge = cardCharge(transaction, null, warnings);
                if (charge == null || purchases.containsKey(charge.externalId())) continue;
                JsonNode metadata = transaction.path("creditCardMetadata");
                String billId = metadata.path("billId").asString("");
                purchases.put(charge.externalId(), new CardTransaction(charge, billId.isBlank() ? null : billId,
                        metadata.path("billForecastDate").asString("")));
            }
            String next = response.path("next").asString("");
            if (next.isBlank()) break;
            String after = cursor(next);
            if (!cursors.add(after)) throw new IllegalStateException("A paginação da Pluggy se repetiu; nenhum dado foi alterado.");
            path = "/v2/transactions?accountId=" + accountId + "&dateFrom=" + start + "&after=" + encode(after);
        }
        if (purchases.size() >= 1000 * 500) throw new IllegalStateException("A sincronização de compras do cartão excedeu o limite de páginas.");
        return List.copyOf(purchases.values());
    }

    /** Purchases in a returned bill take its closing date; the others belong to the open bill. */
    private List<PluggySnapshot.CardCharge> cardCharges(List<CardTransaction> purchases,
                                                         List<PluggySnapshot.CardBill> bills) {
        Map<String, PluggySnapshot.CardBill> billsById = new HashMap<>();
        for (PluggySnapshot.CardBill bill : bills) billsById.put(bill.externalId(), bill);
        LocalDate lastClosing = bills.stream().map(PluggySnapshot.CardBill::closingDate)
                .max(LocalDate::compareTo).orElse(null);
        List<PluggySnapshot.CardCharge> charges = new ArrayList<>();
        for (CardTransaction purchase : purchases) {
            PluggySnapshot.CardBill bill = purchase.billId() == null ? null : billsById.get(purchase.billId());
            LocalDate billedOn = bill != null ? bill.closingDate()
                    : openBillClosing(purchase.charge().purchaseDate(), lastClosing, purchase.forecast());
            charges.add(purchase.charge().withBilledOn(billedOn));
        }
        return projectInstallments(dropRefundedInstallments(charges), lastClosing);
    }

    private static String installmentKey(PluggySnapshot.CardCharge charge) {
        return charge.totalInstallments() + "|" + INSTALLMENT_NOISE.matcher(charge.description().toLowerCase(Locale.ROOT))
                .replaceAll("").replaceAll("\\s+", " ").trim();
    }

    /**
     * When the first installment of a purchase is refunded (a credit with the same amount, after the purchase),
     * the institution keeps listing the remaining installments as upcoming. They are dropped; the purchase and
     * its refund stay and cancel each other.
     */
    static List<PluggySnapshot.CardCharge> dropRefundedInstallments(List<PluggySnapshot.CardCharge> charges) {
        List<PluggySnapshot.CardCharge> result = new ArrayList<>(charges);
        BigDecimal tolerance = new BigDecimal("0.05");
        for (PluggySnapshot.CardCharge refund : charges) {
            String text = refund.description().toLowerCase(Locale.ROOT);
            if (refund.amount().signum() >= 0 || !(text.contains("estorno") || text.contains("reembolso") || text.contains("cancel"))) continue;
            charges.stream()
                    .filter(c -> c.amount().signum() > 0 && Objects.equals(c.installmentNumber(), 1)
                            && c.amount().add(refund.amount()).abs().compareTo(tolerance) <= 0
                            && !c.purchaseDate().isAfter(refund.purchaseDate()))
                    .max(Comparator.comparing(PluggySnapshot.CardCharge::purchaseDate))
                    .ifPresent(purchase -> {
                        String key = installmentKey(purchase);
                        result.removeIf(c -> c.installmentNumber() != null && c.amount().signum() > 0
                                && installmentKey(c).equals(key) && c.installmentNumber() > 1
                                && c.amount().subtract(purchase.amount()).abs().compareTo(tolerance) <= 0
                                && c.purchaseDate().isAfter(refund.purchaseDate()));
                    });
        }
        return List.copyOf(result);
    }

    private static final java.util.regex.Pattern INSTALLMENT_NOISE =
            java.util.regex.Pattern.compile("\\d+\\s*/\\s*\\d+|parc\\w*|\\d+");

    /** The same installment may be listed under another description; compare number, total, amount and month. */
    private static boolean alreadyListed(List<PluggySnapshot.CardCharge> charges, PluggySnapshot.CardCharge reference,
                                         int number, YearMonth month) {
        return charges.stream().anyMatch(charge -> !charge.projected()
                && Objects.equals(charge.totalInstallments(), reference.totalInstallments())
                && Objects.equals(charge.installmentNumber(), number)
                && charge.amount().subtract(reference.amount()).abs().compareTo(new BigDecimal("0.05")) <= 0
                && Math.abs(YearMonth.from(charge.billedOn()).until(month, java.time.temporal.ChronoUnit.MONTHS)) <= 1);
    }

    /**
     * Some institutions never list the installments that have not been posted yet (or the one of the current
     * cycle), so a bill built only from listed purchases misses them. Installments of the same purchase are
     * recognised by description and total (the original purchase date is not reliable across banks); the
     * missing ones after the last listed installment are projected into the following bills, with the same
     * amount. Ambiguous groups (repeated installment numbers or different amounts) are left alone, as are
     * purchases whose last listed installment is older than the previous bill (finished or no longer reported).
     */
    static List<PluggySnapshot.CardCharge> projectInstallments(List<PluggySnapshot.CardCharge> charges,
                                                               LocalDate lastClosing) {
        if (lastClosing == null) return List.copyOf(charges);
        Map<String, List<PluggySnapshot.CardCharge>> groups = new LinkedHashMap<>();
        for (PluggySnapshot.CardCharge charge : charges) {
            if (charge.installmentNumber() == null) continue;
            String description = INSTALLMENT_NOISE.matcher(charge.description().toLowerCase(Locale.ROOT)).replaceAll("")
                    .replaceAll("\\s+", " ").trim();
            groups.computeIfAbsent(charge.totalInstallments() + "|" + description, key -> new ArrayList<>()).add(charge);
        }
        List<PluggySnapshot.CardCharge> result = new ArrayList<>(charges);
        YearMonth lastBillMonth = YearMonth.from(lastClosing);
        for (List<PluggySnapshot.CardCharge> group : groups.values()) {
            Set<Integer> numbers = new HashSet<>();
            boolean ambiguous = false;
            for (PluggySnapshot.CardCharge charge : group) ambiguous |= !numbers.add(charge.installmentNumber());
            BigDecimal min = group.stream().map(PluggySnapshot.CardCharge::amount).min(BigDecimal::compareTo).orElseThrow();
            BigDecimal max = group.stream().map(PluggySnapshot.CardCharge::amount).max(BigDecimal::compareTo).orElseThrow();
            if (ambiguous || max.subtract(min).compareTo(new BigDecimal("0.05")) > 0) continue;
            PluggySnapshot.CardCharge last = group.stream()
                    .max(Comparator.comparing(PluggySnapshot.CardCharge::installmentNumber)).orElseThrow();
            YearMonth lastMonth = YearMonth.from(last.billedOn());
            if (lastMonth.isBefore(lastBillMonth.minusMonths(1))) continue;
            for (int number = last.installmentNumber() + 1; number <= last.totalInstallments(); number++) {
                int offset = number - last.installmentNumber();
                YearMonth month = lastMonth.plusMonths(offset);
                if (alreadyListed(charges, last, number, month)) continue;
                LocalDate billedOn = month.equals(lastBillMonth) ? lastClosing
                        : month.atDay(Math.min(lastClosing.getDayOfMonth(), month.lengthOfMonth()));
                YearMonth dueMonth = YearMonth.from(last.purchaseDate()).plusMonths(offset);
                LocalDate chargedOn = dueMonth.atDay(Math.min(last.purchaseDate().getDayOfMonth(), dueMonth.lengthOfMonth()));
                result.add(new PluggySnapshot.CardCharge("projected:" + last.externalId() + ":" + number,
                        last.description(), last.amount(), chargedOn, billedOn, number, last.totalInstallments(), true));
            }
        }
        return List.copyOf(result);
    }

    /**
     * Purchases not yet in a bill belong to the open bill. Its closing date is projected from the last real
     * closing date (same day, next cycles); without bills, the provider forecast or the purchase date is used.
     */
    static LocalDate openBillClosing(LocalDate purchaseDate, LocalDate lastClosing, String forecast) {
        if (lastClosing != null) {
            int day = lastClosing.getDayOfMonth();
            YearMonth month = YearMonth.from(lastClosing);
            LocalDate closing = lastClosing;
            for (int i = 0; i < 240 && closing.isBefore(purchaseDate); i++) {
                month = month.plusMonths(1);
                closing = month.atDay(Math.min(day, month.lengthOfMonth()));
            }
            return closing;
        }
        if (forecast != null && forecast.length() >= 10) {
            try { return LocalDate.parse(forecast.substring(0, 10)); }
            catch (DateTimeException ignored) { return purchaseDate; }
        }
        return purchaseDate;
    }

    /**
     * Credits that reduce a bill (refunds, reversed fees, installment conversions, discounts): every credit except
     * the payment of the bill itself.
     * The institution's total only matches the sum of purchases when these are subtracted.
     */
    static boolean isRefundCredit(JsonNode transaction) {
        String operation = transaction.path("operationType").asString("");
        String description = transaction.path("description").asString("").toLowerCase(Locale.ROOT);
        return !"PAGAMENTO_FATURA".equals(operation) && !description.contains("pagamento") && !description.contains("pgto");
    }

    private PluggySnapshot.CardCharge cardCharge(JsonNode transaction, LocalDate billedOn, Set<String> warnings) {
        String status = transaction.path("status").asString("POSTED");
        if (!"POSTED".equals(status) && !"PENDING".equals(status)) return null;
        BigDecimal amount;
        if ("BRL".equals(transaction.path("currencyCode").asString(""))) amount = requiredMoney(transaction, "amount");
        else if (transaction.path("amountInAccountCurrency").isNumber()) amount = requiredMoney(transaction, "amountInAccountCurrency");
        else { warnings.add("Compras de cartão sem valor convertido para BRL não foram importadas."); return null; }
        if (amount.signum() == 0) return null;
        boolean expense = transactionType(transaction.path("type").asString(""), amount) == TransactionType.EXPENSE;
        if (!expense && !isRefundCredit(transaction)) return null; // bill payments are not purchases
        amount = expense ? amount.abs() : amount.abs().negate();
        JsonNode metadata = transaction.path("creditCardMetadata");
        Integer number = metadata.path("installmentNumber").isNumber() ? metadata.path("installmentNumber").asInt() : null;
        Integer total = metadata.path("totalInstallments").isNumber() ? metadata.path("totalInstallments").asInt() : null;
        if (number == null || total == null || number < 1 || total < 2 || number > total) { number = null; total = null; }
        return new PluggySnapshot.CardCharge(requiredId(transaction),
                text(transaction, "description", "Compra no cartão", 180), amount,
                date(transaction.path("date").asString("")), billedOn, number, total, false);
    }

    private List<PluggySnapshot.Movement> movements(String accountId, String key, LocalDate start, Set<String> warnings) {
        List<PluggySnapshot.Movement> movements = new ArrayList<>();
        String path = "/v2/transactions?accountId=" + accountId + "&dateFrom=" + start;
        Set<String> cursors = new HashSet<>();
        for (int page = 0; page < 1000; page++) {
            JsonNode response = send(path, key, null);
            for (JsonNode transaction : results(response)) {
                if (!"POSTED".equals(transaction.path("status").asString("POSTED"))) continue;
                BigDecimal amount;
                if ("BRL".equals(transaction.path("currencyCode").asString(""))) {
                    amount = requiredMoney(transaction, "amount");
                } else if (transaction.path("amountInAccountCurrency").isNumber()) {
                    amount = requiredMoney(transaction, "amountInAccountCurrency");
                } else {
                    warnings.add("Lançamentos sem valor convertido para BRL não foram importados.");
                    continue;
                }
                if (amount.signum() == 0) continue;
                TransactionType type = transactionType(transaction.path("type").asString(""), amount);
                LocalDate date = date(transaction.path("date").asString(""));
                if (date.isBefore(start)) continue;
                movements.add(new PluggySnapshot.Movement(requiredId(transaction), text(transaction, "description", "Lançamento bancário", 180),
                        amount.abs(), type, date));
            }
            String next = response.path("next").asString("");
            if (next.isBlank()) return movements;
            String after = cursor(next);
            if (!cursors.add(after)) throw new IllegalStateException("A paginação da Pluggy se repetiu; nenhum dado foi alterado.");
            path = "/v2/transactions?accountId=" + accountId + "&dateFrom=" + start + "&after=" + encode(after);
        }
        throw new IllegalStateException("A sincronização excedeu o limite de páginas. Nenhum dado foi alterado.");
    }

    private List<PluggySnapshot.Position> positions(String itemId, String key, String institution, Set<String> warnings) {
        List<PluggySnapshot.Position> positions = new ArrayList<>();
        for (int page = 1; page <= 1000; page++) {
            JsonNode response = send("/investments?itemId=" + itemId + "&pageSize=500&page=" + page, key, null);
            List<JsonNode> rows = results(response);
            for (JsonNode position : rows) {
                if (!"BRL".equals(position.path("currencyCode").asString(""))) {
                    warnings.add("Investimentos em outras moedas não foram importados.");
                    continue;
                }
                if ("TOTAL_WITHDRAWAL".equals(position.path("status").asString(""))) continue;
                InvestmentType type;
                try { type = InvestmentType.valueOf(position.path("type").asString("OTHER")); }
                catch (IllegalArgumentException ignored) { type = InvestmentType.OTHER; }
                BigDecimal current = requiredMoney(position, "balance");
                if (current.signum() < 0) throw new IllegalStateException("Uma posição possui valor negativo não suportado. Nenhum dado foi alterado.");
                BigDecimal original = optionalMoney(position, "amountOriginal");
                if (original != null && original.signum() < 0) original = null;
                BigDecimal quantity = position.path("quantity").isNumber() ? new BigDecimal(position.path("quantity").asString()).setScale(8, RoundingMode.HALF_UP) : null;
                if (quantity != null && quantity.signum() < 0) quantity = null;
                String reference = position.path("date").asString("");
                if (reference.isBlank()) {
                    warnings.add("Uma posição sem data de referência recebeu a data da importação.");
                }
                InvestmentRequest data = new InvestmentRequest(text(position, "name", "Investimento", 180),
                        text(position, "code", "", 80),
                        limit(position.path("institution").path("name").asString(institution), 100), type,
                        quantity, original, current, reference.isBlank() ? LocalDate.now(ZoneId.of("America/Sao_Paulo")) : date(reference));
                positions.add(new PluggySnapshot.Position(requiredId(position), itemId, data));
            }
            int totalPages = response.path("totalPages").asInt(0);
            if ((totalPages > 0 && page >= totalPages) || (totalPages == 0 && rows.size() < 500)) return positions;
        }
        throw new IllegalStateException("A sincronização de investimentos excedeu o limite de páginas.");
    }

    JsonNode send(String path, String key, String body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json");
        if (key != null) request.header("X-API-KEY", key);
        if (body != null) request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new IllegalStateException("Acesso negado pela Pluggy. Confira as credenciais de desenvolvimento e o consentimento do Meu Pluggy.");
            }
            if (response.statusCode() == 429) throw new IllegalStateException("Limite de consultas da Pluggy atingido. Aguarde antes de sincronizar novamente.");
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("A Pluggy respondeu com erro HTTP " + response.statusCode() + ". Tente mais tarde ou verifique a conexão no Meu Pluggy.");
            }
            return mapper.readTree(response.body());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Sincronização interrompida.");
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível conectar à Pluggy. Verifique a conexão de internet.");
        }
    }

    static TransactionType transactionType(String type, BigDecimal amount) {
        if ("DEBIT".equals(type)) return TransactionType.EXPENSE;
        if ("CREDIT".equals(type)) return TransactionType.INCOME;
        return amount.signum() < 0 ? TransactionType.EXPENSE : TransactionType.INCOME;
    }

    /** When Meu Pluggy last refreshed this item from the institution (it does not refresh on its own schedule). */
    static java.time.Instant sourceUpdatedAt(JsonNode item) {
        String value = item.path("lastUpdatedAt").asString("");
        try { return value.isBlank() ? null : java.time.Instant.parse(value); }
        catch (DateTimeException exception) { return null; }
    }

    /** Bill dates arrive as midnight UTC markers of a calendar day; shifting them to Brazil would show the day before. */
    static LocalDate calendarDate(String value) {
        return LocalDate.parse(value.substring(0, Math.min(10, value.length())));
    }

    static LocalDate date(String value) {
        if (value.length() == 10) return LocalDate.parse(value);
        return OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.of("America/Sao_Paulo")).toLocalDate();
    }

    private static String cursor(String next) {
        if (!next.startsWith("?")) throw new IllegalStateException("Cursor inesperado recebido da Pluggy.");
        for (String pair : next.substring(1).split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && "after".equals(parts[0])) return URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
        }
        throw new IllegalStateException("Cursor ausente na resposta da Pluggy.");
    }
    private static String encode(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8); }
    private static List<JsonNode> results(JsonNode response) {
        if (!response.path("results").isArray()) throw new IllegalStateException("Resposta inesperada da Pluggy. Nenhum dado foi alterado.");
        List<JsonNode> result = new ArrayList<>();
        response.path("results").forEach(result::add);
        return result;
    }
    private static String requiredId(JsonNode node) { return UUID.fromString(node.path("id").asString("")).toString(); }
    private static BigDecimal requiredMoney(JsonNode node, String field) {
        BigDecimal value = optionalMoney(node, field);
        if (value == null) throw new IllegalStateException("Dados financeiros incompletos na Pluggy. Nenhum dado foi alterado.");
        return value;
    }
    private static BigDecimal optionalMoney(JsonNode node, String field) {
        return node.path(field).isNumber() ? new BigDecimal(node.path(field).asString()).setScale(2, RoundingMode.HALF_UP) : null;
    }
    private static String text(JsonNode node, String field, String fallback, int max) {
        String value = node.path(field).asString(fallback).trim();
        return limit(value.isBlank() ? fallback : value, max);
    }
    private static String limit(String text, int max) { return text.substring(0, Math.min(text.length(), max)); }
}
