package br.com.fincontrol.pluggy;

import br.com.fincontrol.account.AccountRepository;
import br.com.fincontrol.investment.InvestmentRepository;
import br.com.fincontrol.creditcard.CreditCardRepository;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class PluggySyncService {
    private final PluggyProperties properties;
    private final PluggyClient client;
    private final PluggyImportService importer;
    private final AccountRepository accounts;
    private final InvestmentRepository investments;
    private final CreditCardRepository creditCards;
    private final br.com.fincontrol.creditcard.CardChargeMatchService matches;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String state = "IDLE";
    private String message = "";
    private PluggyImportService.Result result;

    public PluggySyncService(PluggyProperties properties, PluggyClient client, PluggyImportService importer,
                             AccountRepository accounts, InvestmentRepository investments,
                             CreditCardRepository creditCards, br.com.fincontrol.creditcard.CardChargeMatchService matches) {
        this.matches = matches;
        this.properties = properties;
        this.client = client;
        this.importer = importer;
        this.accounts = accounts;
        this.investments = investments;
        this.creditCards = creditCards;
    }

    public record Status(boolean configured, String state, String message, Instant lastSync,
                         PluggyImportService.Result result) { }

    public synchronized Status status() {
        Instant lastAccount = accounts.lastSync();
        Instant lastInvestment = investments.lastSync();
        Instant latest = latest(lastAccount, latest(lastInvestment, creditCards.lastSync()));
        return new Status(properties.configured(), properties.configured() ? state : "NOT_CONFIGURED", message, latest, result);
    }

    private Instant latest(Instant first, Instant second) {
        if (first == null) return second;
        if (second == null) return first;
        return first.isAfter(second) ? first : second;
    }

    public synchronized Status start() {
        if (!properties.configured()) throw new IllegalArgumentException("Execute python3 scripts/setup_pluggy.py no computador e reinicie a aplicação.");
        properties.itemIds(); // Reject malformed configuration before starting the background job.
        if ("RUNNING".equals(state)) return status();
        state = "RUNNING";
        message = "Buscando as informações já autorizadas no Meu Pluggy…";
        executor.submit(this::run);
        return status();
    }

    private void run() {
        try {
            PluggyImportService.Result imported = importer.apply(client.fetchSnapshot());
            int pending = matches.proposeMatches();
            synchronized (this) {
                result = imported;
                state = "SUCCESS";
                message = "Sincronização concluída. Os registros manuais foram preservados."
                        + (pending > 0 ? " Há " + pending + " compra(s) manual(is) parecida(s) com compras importadas em Pendências." : "");
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            synchronized (this) {
                state = "ERROR";
                // Never return raw provider bodies, tokens, or credentials.
                message = exception.getMessage() != null && exception.getMessage().length() < 250
                        ? exception.getMessage() : "Resposta inesperada da Pluggy. Nenhum dado foi alterado.";
            }
        } catch (Exception exception) {
            synchronized (this) {
                state = "ERROR";
                message = "Não foi possível concluir a importação. Nenhum dado foi alterado. Confira a conexão e tente novamente.";
            }
        }
    }

    @PreDestroy
    void stop() { executor.shutdownNow(); }
}
