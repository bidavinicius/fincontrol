package br.com.fincontrol.pluggy;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import br.com.fincontrol.transaction.TransactionType;

class PluggyClientTest {
    private static final String ITEM = "00000000-0000-0000-0000-000000000001";
    private static final String ACCOUNT = "00000000-0000-0000-0000-000000000002";
    private static final String CARD = "00000000-0000-0000-0000-000000000006";
    private HttpServer server;
    private PluggyClient client;
    private String mode = "ok";
    private final AtomicInteger transactionPages = new AtomicInteger();

    @BeforeEach void setup() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String body;
            int status=200;
            if (path.equals("/auth")) {
                assertEquals("POST", exchange.getRequestMethod());
                String credentials = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                assertTrue(credentials.contains("dummy-secret"));
                body="{\"apiKey\":\"test-key\"}";
                if (mode.equals("denied")) { status=401;body="{\"error\":\"private-provider-details\"}"; }
            } else {
                assertEquals("test-key",exchange.getRequestHeaders().getFirst("X-API-KEY"));
                if (path.equals("/items/"+ITEM)) {
                    body="{\"status\":\"UPDATED\",\"connector\":{\"id\":"+(mode.equals("paid")?201:200)+",\"name\":\"MeuPluggy\",\"products\":[\"INVESTMENTS\"]}}";
                } else if (path.equals("/accounts")) {
                    body="{\"results\":[{\"id\":\""+ACCOUNT+"\",\"type\":\"BANK\",\"subtype\":\"CHECKING_ACCOUNT\",\"name\":\"Conta\",\"currencyCode\":\"BRL\",\"balance\":850.10},{\"id\":\""+CARD+"\",\"type\":\"CREDIT\",\"subtype\":\"CREDIT_CARD\",\"name\":\"Mastercard Black\",\"currencyCode\":\"BRL\",\"balance\":420.50,\"creditData\":{\"creditLimit\":5000,\"availableCreditLimit\":4579.50}}]}";
                } else if (path.equals("/v2/transactions")) {
                    transactionPages.incrementAndGet();
                    boolean card = exchange.getRequestURI().getQuery().contains(CARD);
                    boolean second = exchange.getRequestURI().getQuery().contains("after=");
                    String date=LocalDate.now(ZoneId.of("America/Sao_Paulo"))+"T12:00:00.000Z";
                    if (card) {
                        String month=LocalDate.now(ZoneId.of("America/Sao_Paulo")).toString().substring(0,7);
                        body="{\"results\":[{\"id\":\"00000000-0000-0000-0000-000000000007\",\"status\":\"PENDING\",\"type\":\"DEBIT\",\"amount\":89.90,\"currencyCode\":\"BRL\",\"description\":\"Compra cartão\",\"date\":\""+date+"\",\"creditCardMetadata\":{\"billForecastDate\":\""+month+"\"}},{\"id\":\"00000000-0000-0000-0000-000000000009\",\"status\":\"POSTED\",\"type\":\"DEBIT\",\"amount\":315.25,\"currencyCode\":\"BRL\",\"description\":\"Compra da fatura\",\"date\":\"2026-09-02T12:00:00.000Z\",\"creditCardMetadata\":{\"billId\":\"00000000-0000-0000-0000-000000000008\"}}],\"next\":null}";
                    } else {
                        body="{\"results\":[{\"id\":\"00000000-0000-0000-0000-00000000000"+(second?4:3)+"\",\"status\":\"POSTED\",\"type\":\""+(second?"CREDIT":"DEBIT")+"\",\"amount\":149.90,\"currencyCode\":\"BRL\",\"description\":\"Movimento\",\"date\":\""+date+"\"}],\"next\":";
                        body+= !second || mode.equals("cycle") ? "\"?accountId="+ACCOUNT+"&after=cursor%2Bvalue%3D\"}" : "null}";
                    }
                } else if (path.equals("/bills")) {
                    body="{\"totalPages\":1,\"results\":[{\"id\":\"00000000-0000-0000-0000-000000000008\",\"dueDate\":\"2026-09-10\",\"billClosingDate\":\"2026-09-03\",\"totalAmount\":315.25,\"totalAmountCurrencyCode\":\"BRL\"}]}";
                } else if (path.equals("/investments")) {
                    body="{\"totalPages\":1,\"results\":[{\"id\":\"00000000-0000-0000-0000-000000000005\",\"name\":\"CDB\",\"type\":\"FIXED_INCOME\",\"currencyCode\":\"BRL\",\"balance\":1100,\"amountOriginal\":null,\"quantity\":1,\"date\":\"2026-09-03\"}]}";
                } else {status=404;body="{}";}
            }
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(status,bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        client = new PluggyClient(JsonMapper.builder().build(),new PluggyProperties("dummy-id","dummy-secret",ITEM),
                HttpClient.newHttpClient(),URI.create("http://localhost:"+server.getAddress().getPort()));
    }

    @AfterEach void stop() { server.stop(0); }

    @Test void shouldAuthenticateFollowCursorAndPreserveUnknownCost() {
        PluggySnapshot snapshot=client.fetchSnapshot();
        assertEquals(1,snapshot.accounts().size());
        assertEquals(1,snapshot.creditCards().size());
        assertEquals(1,snapshot.creditCards().get(0).bills().size());
        PluggySnapshot.CardBill bill=snapshot.creditCards().get(0).bills().get(0);
        assertEquals(LocalDate.of(2026,9,3),bill.closingDate());
        assertEquals(LocalDate.of(2026,9,3),snapshot.creditCards().get(0).charges().stream()
                .filter(c->c.externalId().endsWith("9")).findFirst().orElseThrow().billedOn());
        // The open bill closes on the next projected cycle after the last real closing date.
        assertEquals(LocalDate.of(2026,9,3).getDayOfMonth(),snapshot.creditCards().get(0).charges().stream()
                .filter(c->c.externalId().endsWith("7")).findFirst().orElseThrow().billedOn().getDayOfMonth());
        assertEquals(2,snapshot.creditCards().get(0).charges().size());
        assertEquals(2,snapshot.accounts().get(0).movements().size());
        assertEquals(3,transactionPages.get());
        assertEquals(new BigDecimal("850.10"),snapshot.accounts().get(0).balance());
        assertEquals(TransactionType.EXPENSE,snapshot.accounts().get(0).movements().get(0).type());
        assertNull(snapshot.investments().get(0).data().investedAmount());
    }

    @Test void shouldProjectOpenBillClosingFromTheLastRealClosingDate() {
        LocalDate lastClosing=LocalDate.of(2026,8,31);
        assertEquals(LocalDate.of(2026,9,30),PluggyClient.openBillClosing(LocalDate.of(2026,9,2),lastClosing,""));
        assertEquals(LocalDate.of(2026,10,31),PluggyClient.openBillClosing(LocalDate.of(2026,10,1),lastClosing,""));
        assertEquals(LocalDate.of(2026,10,12),PluggyClient.openBillClosing(LocalDate.of(2026,9,2),null,"2026-10-12"));
        assertEquals(LocalDate.of(2026,9,2),PluggyClient.openBillClosing(LocalDate.of(2026,9,2),null,""));
    }

    @Test void shouldRejectNonPersonalConnector() {
        mode="paid";
        assertThrows(IllegalArgumentException.class,client::fetchSnapshot);
        assertEquals(0,transactionPages.get());
    }

    @Test void shouldStopRepeatedCursor() {
        mode="cycle";
        assertThrows(IllegalStateException.class,client::fetchSnapshot);
        assertEquals(2,transactionPages.get());
    }

    @Test void shouldNotLeakProviderErrorsOrSecrets() {
        mode="denied";
        String message=assertThrows(IllegalStateException.class,client::fetchSnapshot).getMessage();
        assertFalse(message.contains("dummy-secret"));
        assertFalse(message.contains("private-provider-details"));
    }

    @Test void shouldInterpretProviderTransactionTypeBeforeSign() {
        assertEquals(TransactionType.EXPENSE,PluggyClient.transactionType("DEBIT",new BigDecimal("10")));
        assertEquals(TransactionType.INCOME,PluggyClient.transactionType("CREDIT",new BigDecimal("-10")));
        assertEquals(TransactionType.EXPENSE,PluggyClient.transactionType("",new BigDecimal("-10")));
    }

    @Test void shouldUseBrazilianDateForTimestamps() {
        assertEquals(LocalDate.of(2026,9,2),PluggyClient.date("2026-09-03T01:00:00Z"));
        assertEquals(LocalDate.of(2026,9,3),PluggyClient.date("2026-09-03"));
    }

    private static PluggySnapshot.CardCharge installment(String id, String description, String amount, int number,
                                                         int total, LocalDate date, LocalDate billedOn) {
        return new PluggySnapshot.CardCharge(id, description, new BigDecimal(amount), date, billedOn, number, total, false);
    }

    @Test void shouldProjectMissingInstallmentsIntoFollowingBills() {
        LocalDate lastClosing=LocalDate.of(2026,9,30);
        var listed=installment("a4","CASAS PARC 04/09","133.33",4,9,LocalDate.of(2026,8,10),LocalDate.of(2026,8,31));
        var result=PluggyClient.projectInstallments(List.of(listed),lastClosing);
        var projected=result.stream().filter(PluggySnapshot.CardCharge::projected).toList();
        assertEquals(5,projected.size());
        assertEquals(5,projected.get(0).installmentNumber());
        assertEquals(LocalDate.of(2026,9,30),projected.get(0).billedOn(),"installment 5 lands in the last real bill");
        assertEquals(LocalDate.of(2026,10,30),projected.get(1).billedOn());
        assertEquals(LocalDate.of(2027,1,30),projected.get(4).billedOn());
        assertEquals(9,projected.get(4).installmentNumber());
        assertEquals(new BigDecimal("133.33"),projected.get(0).amount());
        assertEquals(LocalDate.of(2026,9,10),projected.get(0).purchaseDate());
        assertTrue(projected.get(0).externalId().startsWith("projected:a4:"));
    }

    @Test void shouldNotProjectInstallmentsAlreadyListedFinishedOrStale() {
        LocalDate lastClosing=LocalDate.of(2026,9,30);
        var listedNext=List.of(
                installment("b1","Loja 1/3","10.00",1,3,LocalDate.of(2026,8,10),LocalDate.of(2026,8,31)),
                installment("b2","Loja 2/3","10.00",2,3,LocalDate.of(2026,9,10),LocalDate.of(2026,9,30)),
                installment("b3","Loja 3/3","10.00",3,3,LocalDate.of(2026,10,10),LocalDate.of(2026,10,30)));
        assertEquals(3,PluggyClient.projectInstallments(listedNext,lastClosing).size());
        var stale=installment("c1","Antiga 2/6","10.00",2,6,LocalDate.of(2026,3,10),LocalDate.of(2026,3,31));
        assertEquals(1,PluggyClient.projectInstallments(List.of(stale),lastClosing).size());
        assertEquals(1,PluggyClient.projectInstallments(List.of(stale),null).size());
    }

    @Test void shouldNotProjectAnInstallmentListedUnderAnotherDescription() {
        LocalDate lastClosing=LocalDate.of(2026,9,30);
        var first=installment("e1","LOJA X","71.84",1,2,LocalDate.of(2026,8,5),LocalDate.of(2026,8,31));
        var second=installment("e2","LOJA X COMPRA PARCELADA","71.83",2,2,LocalDate.of(2026,8,27),LocalDate.of(2026,8,31));
        assertEquals(2,PluggyClient.projectInstallments(List.of(first,second),lastClosing).size());
    }

    @Test void shouldTellRefundsFromBillPayments() throws Exception {
        var mapper=JsonMapper.builder().build();
        assertTrue(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"ESTORNO\",\"description\":\"Estorno de compra\"}")));
        assertTrue(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"PAGAMENTO\",\"description\":\"Estorno de Uber\"}")));
        assertTrue(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"OPERACOES_CREDITO_CONTRATADAS_CARTAO\",\"description\":\"Crédito de parcelamento de compra\"}")));
        assertFalse(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"PAGAMENTO_FATURA\",\"description\":\"Pagamento recebido\"}")));
        assertFalse(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"PAGAMENTO\",\"description\":\"Pagamento recebido\"}")));
        assertTrue(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"TARIFA\",\"description\":\"TRA-7610519-20260825-UT\"}")));
        assertTrue(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"PAGAMENTO\",\"description\":\"MERCADOLIVRE*MERCADOLIVARUJA\"}")));
        assertFalse(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"PAGAMENTO_FATURA\",\"description\":\"TRA-7610519-20260930-U\"}")));
        assertFalse(PluggyClient.isRefundCredit(mapper.readTree("{\"operationType\":\"PAGAMENTO_FATURA\",\"description\":\"PGTO. CASH AG. 3048\"}")));
    }

    @Test void shouldDropUpcomingInstallmentsOfARefundedPurchase() {
        var first=installment("r1","Amazon 1/12","70.75",1,12,LocalDate.of(2026,9,4),LocalDate.of(2026,10,30));
        var second=installment("r2","Amazon 2/12","70.75",2,12,LocalDate.of(2026,10,4),LocalDate.of(2026,11,30));
        var third=installment("r3","Amazon 3/12","70.75",3,12,LocalDate.of(2026,11,4),LocalDate.of(2026,12,30));
        var other=installment("o2","Amazon 2/12","66.58",2,12,LocalDate.of(2026,10,9),LocalDate.of(2026,11,30));
        var refund=new PluggySnapshot.CardCharge("c1","Estorno de compra",new BigDecimal("-70.75"),LocalDate.of(2026,9,10),LocalDate.of(2026,10,30));
        var result=PluggyClient.dropRefundedInstallments(List.of(first,second,third,other,refund));
        assertEquals(List.of("r1","o2","c1"),result.stream().map(PluggySnapshot.CardCharge::externalId).toList());
        assertEquals(0,result.stream().map(PluggySnapshot.CardCharge::amount).reduce(BigDecimal.ZERO,BigDecimal::add)
                .subtract(new BigDecimal("66.58")).signum(),"purchase and refund cancel each other");
    }

    @Test void shouldReadWhenMeuPluggyLastRefreshedTheItem() {
        var item=JsonMapper.builder().build().readTree("{\"lastUpdatedAt\":\"2026-10-12T00:08:15.855Z\"}");
        assertEquals(java.time.Instant.parse("2026-10-12T00:08:15.855Z"),PluggyClient.sourceUpdatedAt(item));
        assertNull(PluggyClient.sourceUpdatedAt(JsonMapper.builder().build().readTree("{}")));
    }

    @Test void shouldKeepBillDatesAsCalendarDays() {
        assertEquals(LocalDate.of(2026,9,29),PluggyClient.calendarDate("2026-09-29T00:00:00.000Z"));
        assertEquals(LocalDate.of(2026,10,10),PluggyClient.calendarDate("2026-10-10"));
    }

    @Test void shouldSkipAmbiguousInstallmentGroups() {
        LocalDate lastClosing=LocalDate.of(2026,9,30);
        var first=installment("d1","Mesma loja 2/4","10.00",2,4,LocalDate.of(2026,9,5),LocalDate.of(2026,9,30));
        var second=installment("d2","Mesma loja 2/4","10.00",2,4,LocalDate.of(2026,9,8),LocalDate.of(2026,9,30));
        assertEquals(2,PluggyClient.projectInstallments(List.of(first,second),lastClosing).size());
        var differentAmount=installment("d3","Mesma loja 3/4","99.00",3,4,LocalDate.of(2026,9,9),LocalDate.of(2026,9,30));
        assertEquals(2,PluggyClient.projectInstallments(List.of(first,differentAmount),lastClosing).size());
    }
}
