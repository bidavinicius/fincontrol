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
}
