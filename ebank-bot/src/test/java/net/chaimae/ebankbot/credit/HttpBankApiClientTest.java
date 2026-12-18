package net.chaimae.ebankbot.credit;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpBankApiClientTest {

    private static final String BOT_KEY = "test-bot-key";

    private HttpServer server;
    private HttpBankApiClient client;
    private final AtomicReference<String> lastCreditRequestBody = new AtomicReference<>();
    private final AtomicReference<String> lastAssociateBody = new AtomicReference<>();
    private final AtomicReference<String> lastAssociateHeader = new AtomicReference<>();
    private final AtomicReference<String> lastCreditHeader = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);

        server.createContext("/api/internal/telegram/associate", exchange -> {
            lastAssociateHeader.set(exchange.getRequestHeaders().getFirst("X-Bot-Api-Key"));
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastAssociateBody.set(body);
            if (!BOT_KEY.equals(lastAssociateHeader.get())) {
                respond(exchange, 401, "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Clé API bot invalide ou absente.\"}");
                return;
            }
            if (body.contains("BADCODE1")) {
                respond(exchange, 400, "{\"status\":400,\"error\":\"Bad Request\",\"message\":\"Code d'association invalide ou expiré. Générez un nouveau code dans Angular.\"}");
                return;
            }
            respond(exchange, 200, "{\"id\":1,\"name\":\"Chaimae\",\"email\":\"Chaimae@gmail.com\"}");
        });

        server.createContext("/api/internal/telegram/unlink", exchange -> {
            lastAssociateHeader.set(exchange.getRequestHeaders().getFirst("X-Bot-Api-Key"));
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });

        server.createContext("/api/internal/telegram/link/", exchange -> {
            if (!BOT_KEY.equals(exchange.getRequestHeaders().getFirst("X-Bot-Api-Key"))) {
                respond(exchange, 401, "{\"message\":\"Clé API bot invalide ou absente.\"}");
                return;
            }
            if (exchange.getRequestURI().getPath().endsWith("/555")) {
                respond(exchange, 200, "{\"id\":1,\"name\":\"Chaimae\",\"email\":\"Chaimae@gmail.com\"}");
            } else {
                respond(exchange, 404, "{\"status\":404,\"error\":\"Not Found\",\"message\":\"Aucun client E-Bank n'est associé à ce compte Telegram.\"}");
            }
        });

        server.createContext("/api/internal/credits/telegram", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (exchange.getRequestMethod().equals("GET")) {
                if (!BOT_KEY.equals(exchange.getRequestHeaders().getFirst("X-Bot-Api-Key"))) {
                    respond(exchange, 401, "{\"message\":\"Clé API bot invalide ou absente.\"}");
                    return;
                }
                if (path.endsWith("/555")) {
                    respond(exchange, 200, """
                            [
                              {"id":77,"reference":"CR-2026-077","customerId":1,"customerName":"Chaimae",
                               "creditType":"PERSONAL","amount":50000.00,"durationMonths":36,
                               "purpose":"Demande de crédit","status":"PENDING","source":"TELEGRAM",
                               "createdAt":"2026-12-17T14:05:00","updatedAt":"2026-12-17T14:05:00",
                               "advisorName":null,"advisorComment":null,"decidedAt":null}
                            ]
                            """);
                } else {
                    respond(exchange, 404, "{\"status\":404,\"error\":\"Not Found\",\"message\":\"Aucun client E-Bank n'est associé à ce compte Telegram.\"}");
                }
                return;
            }
            lastCreditHeader.set(exchange.getRequestHeaders().getFirst("X-Bot-Api-Key"));
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastCreditRequestBody.set(body);
            if (!BOT_KEY.equals(lastCreditHeader.get())) {
                respond(exchange, 401, "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Clé API bot invalide ou absente.\"}");
                return;
            }
            if (body.contains("\"amount\":50.0") || body.contains("\"amount\":50,")) {
                respond(exchange, 400, """
                        {"status":400,"error":"Validation Failed",
                         "message":"La demande contient des champs invalides.",
                         "fieldErrors":{"amount":"Le montant doit être au moins 100 MAD"}}
                        """);
                return;
            }
            respond(exchange, 201, """
                    {"id":77,"reference":"CR-2026-077","customerId":1,"customerName":"Chaimae",
                     "creditType":"PERSONAL","amount":50000.00,"durationMonths":36,
                     "purpose":"Demande de crédit","status":"PENDING","source":"TELEGRAM",
                     "createdAt":"2026-12-17T14:05:00","updatedAt":"2026-12-17T14:05:00",
                     "advisorName":null,"advisorComment":null,"decidedAt":null}
                    """);
        });

        server.start();
        String baseUrl = "http://localhost:" + server.getAddress().getPort();
        client = new HttpBankApiClient(baseUrl, BOT_KEY);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void associateTelegramSendsCodeAndBotKeyAndParsesLinkedCustomer() {
        CustomerInfo customer = client.associateTelegram("AB12CD34", 555L);

        assertThat(lastAssociateHeader.get()).isEqualTo(BOT_KEY);
        assertThat(lastAssociateBody.get()).contains("\"code\":\"AB12CD34\"").contains("\"telegramUserId\":555");
        assertThat(customer.id()).isEqualTo(1L);
        assertThat(customer.name()).isEqualTo("Chaimae");
        assertThat(customer.email()).isEqualTo("Chaimae@gmail.com");
    }

    @Test
    void associateTelegramExtractsBackendErrorMessage() {
        assertThatThrownBy(() -> client.associateTelegram("BADCODE1", 555L))
                .isInstanceOf(BankApiException.class)
                .hasMessageContaining("Code d'association invalide ou expiré");
    }

    @Test
    void wrongBotKeyIsRejectedByBackend() {
        HttpBankApiClient wrongKeyClient = new HttpBankApiClient(
                "http://localhost:" + server.getAddress().getPort(), "wrong-key");

        assertThatThrownBy(() -> wrongKeyClient.getTelegramLink(555L))
                .isInstanceOf(BankApiException.class)
                .hasMessageContaining("Clé API bot invalide");
    }

    @Test
    void unlinkTelegramCallsInternalEndpointWithBotKey() {
        client.unlinkTelegram(555L);
        assertThat(lastAssociateHeader.get()).isEqualTo(BOT_KEY);
    }

    @Test
    void getTelegramLinkReturnsCustomerOrBackendError() {
        assertThat(client.getTelegramLink(555L).name()).isEqualTo("Chaimae");
        assertThatThrownBy(() -> client.getTelegramLink(999L))
                .isInstanceOf(BankApiException.class)
                .hasMessageContaining("Aucun client E-Bank n'est associé");
    }

    @Test
    void submitTelegramCreditUsesTelegramUserIdOnlyAndParsesReference() {
        CreditRequestInfo created = client.submitTelegramCredit(new TelegramCreditPayload(
                555L, new BigDecimal("50000.00"), 36, null, null));

        String sentJson = lastCreditRequestBody.get();
        assertThat(sentJson)
                .contains("\"telegramUserId\":555")
                .contains("\"amount\":50000")
                .contains("\"durationMonths\":36")
                .doesNotContain("customerId");
        assertThat(lastCreditHeader.get()).isEqualTo(BOT_KEY);

        assertThat(created.id()).isEqualTo(77L);
        assertThat(created.reference()).isEqualTo("CR-2026-077");
        assertThat(created.status()).isEqualTo("PENDING");
        assertThat(created.source()).isEqualTo("TELEGRAM");
        assertThat(created.customerId()).isEqualTo(1L);
        assertThat(created.amount()).isEqualByComparingTo("50000.00");
    }

    @Test
    void submitTelegramCreditExtractsValidationMessage() {
        assertThatThrownBy(() -> client.submitTelegramCredit(new TelegramCreditPayload(
                555L, new BigDecimal("50"), 36, null, null)))
                .isInstanceOf(BankApiException.class)
                .hasMessageContaining("champs invalides")
                .hasMessageContaining("au moins 100 MAD");
    }

    @Test
    void getTelegramCreditsDeserializesListWithReference() {
        List<CreditRequestInfo> credits = client.getTelegramCredits(555L);

        assertThat(credits).hasSize(1);
        CreditRequestInfo credit = credits.get(0);
        assertThat(credit.id()).isEqualTo(77L);
        assertThat(credit.reference()).isEqualTo("CR-2026-077");
        assertThat(credit.status()).isEqualTo("PENDING");
        assertThat(credit.createdAt()).isEqualTo("2026-12-17T14:05:00");
    }

    @Test
    void getTelegramCreditsForUnknownTelegramUserThrowsBankApiException() {
        assertThatThrownBy(() -> client.getTelegramCredits(999L))
                .isInstanceOf(BankApiException.class)
                .hasMessageContaining("Aucun client E-Bank");
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
