package net.chaimae.creditservice;

import net.chaimae.creditservice.client.CustomerClient;
import net.chaimae.creditservice.dto.CustomerDto;
import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.entities.TelegramAssociationCode;
import net.chaimae.creditservice.repository.CreditRequestRepository;
import net.chaimae.creditservice.repository.TelegramAssociationCodeRepository;
import net.chaimae.creditservice.repository.TelegramLinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "credit.seed.enabled=false",
        "ebank.kafka.auto-create-topics=false",
        "spring.kafka.admin.auto-create=false",
        "spring.kafka.listener.auto-startup=false"
})
@AutoConfigureMockMvc
class CreditApiIntegrationTest {

    private static final String BOT_KEY = "ebank-bot-secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CreditRequestRepository creditRequestRepository;

    @Autowired
    private TelegramLinkRepository telegramLinkRepository;

    @Autowired
    private TelegramAssociationCodeRepository associationCodeRepository;

    @MockitoBean
    private CustomerClient customerClient;

    @MockitoBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @BeforeEach
    void setUp() {
        creditRequestRepository.deleteAll();
        telegramLinkRepository.deleteAll();
        associationCodeRepository.deleteAll();
        reset(kafkaTemplate);
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        when(customerClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Chaimae", "Chaimae@gmail.com"));
        when(customerClient.getCustomer(2L)).thenReturn(new CustomerDto(2L, "Halima", "Halima@gmail.com"));
        when(customerClient.findByEmail("chaimae@gmail.com")).thenReturn(new CustomerDto(1L, "Chaimae", "Chaimae@gmail.com"));
        when(customerClient.findByEmail("halima@gmail.com")).thenReturn(new CustomerDto(2L, "Halima", "Halima@gmail.com"));
    }

    // ------------------------------------------------------------------ authentication & roles

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/credits").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50000,\"durationMonths\":36}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/credits")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/telegram/association-code")).andExpect(status().isUnauthorized());
    }

    @Test
    void clientDepositUsesJwtIdentityAndIgnoresCustomerIdSentByAngular() throws Exception {
        MvcResult result = mockMvc.perform(asClient1(post("/api/credits"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":2,"amount":50000,"durationMonths":36}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.customerName").value("Chaimae"))
                .andExpect(jsonPath("$.source").value("WEB"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.creditType").value("PERSONAL"))
                .andExpect(jsonPath("$.purpose").value("Demande de crédit"))
                .andReturn();

        Map<String, Object> body = readMap(result);
        String reference = (String) body.get("reference");
        assertThat(reference).matches("CR-\\d{4}-\\d{3}");

        verify(kafkaTemplate).send(
                eq("credit-request-created"),
                eq(reference),
                argThat(payload -> payload.contains("\"eventType\":\"CreditRequestCreated\"")
                        && payload.contains("\"reference\":\"" + reference + "\"")
                        && payload.contains("\"clientId\":\"1\"")
                        && payload.contains("\"channel\":\"ANGULAR\"")));

        // Invalid payload is rejected before saving or publishing anything.
        mockMvc.perform(asClient1(post("/api/credits"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50,\"durationMonths\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amount").exists())
                .andExpect(jsonPath("$.fieldErrors.durationMonths").exists());
        assertThat(creditRequestRepository.count()).isEqualTo(1);
    }

    @Test
    void clientWithoutCustomerIdClaimFallsBackToVerifiedEmail() throws Exception {
        MockHttpServletRequestBuilder request = post("/api/credits")
                .with(jwt().jwt(j -> j.subject("kc-client-1")
                                .claim("email", "chaimae@gmail.com")
                                .claim("preferred_username", "client1")
                                .claim("realm_access", Map.of("roles", List.of("ROLE_CLIENT"))))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":15000,\"durationMonths\":18}");

        mockMvc.perform(request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.customerName").value("Chaimae"));
        verify(customerClient).findByEmail("chaimae@gmail.com");
    }

    // ------------------------------------------------------------------ client isolation

    @Test
    void clientOnlySeesOwnRequestsAndCannotAccessAnotherClientRequestByIdOrReference() throws Exception {
        Map<String, Object> client1Request = createCredit(this::asClient1, 50000, 36);
        Map<String, Object> client2Request = createCredit(this::asClient2, 80000, 48);
        Number client1Id = (Number) client1Request.get("id");
        Number client2Id = (Number) client2Request.get("id");
        String client2Reference = (String) client2Request.get("reference");

        // Own list
        mockMvc.perform(asClient1(get("/api/credits/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(client1Id.intValue()));

        // Own request by id and reference
        mockMvc.perform(asClient1(get("/api/credits/{id}", client1Id.longValue())))
                .andExpect(status().isOk());
        mockMvc.perform(asClient1(get("/api/credits/reference/{ref}", (String) client1Request.get("reference"))))
                .andExpect(status().isOk());

        // Another client's request -> 403 (id, reference, customer id)
        mockMvc.perform(asClient1(get("/api/credits/{id}", client2Id.longValue())))
                .andExpect(status().isForbidden());
        mockMvc.perform(asClient1(get("/api/credits/reference/{ref}", client2Reference)))
                .andExpect(status().isForbidden());
        mockMvc.perform(asClient1(get("/api/credits/customer/{customerId}", 2)))
                .andExpect(status().isForbidden());

        // Client-only restrictions on advisor endpoints
        mockMvc.perform(asClient1(get("/api/credits"))).andExpect(status().isForbidden());
        mockMvc.perform(asClient1(get("/api/credits/statistics"))).andExpect(status().isForbidden());
        mockMvc.perform(asClient1(patch("/api/credits/{id}/approve", client1Id.longValue()))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(asClient1(patch("/api/credits/{id}/reject", client1Id.longValue()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"x\"}"))
                .andExpect(status().isForbidden());

        // Advisor can read every request
        mockMvc.perform(asAdvisor(get("/api/credits")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(asAdvisor(get("/api/credits/{id}", client2Id.longValue())))
                .andExpect(status().isOk());
        verify(kafkaTemplate, never()).send(eq("credit-request-decided"), anyString(), anyString());
    }

    // ------------------------------------------------------------------ advisor decisions, events, statistics

    @Test
    void advisorApprovesRejectsPublishesDecidedEventsAndStatisticsIncludeAverageDelay() throws Exception {
        Map<String, Object> request1 = createCredit(this::asClient1, 50000, 36);
        Map<String, Object> request2 = createCredit(this::asClient2, 80000, 48);
        long id1 = ((Number) request1.get("id")).longValue();
        long id2 = ((Number) request2.get("id")).longValue();
        String ref1 = (String) request1.get("reference");
        String ref2 = (String) request2.get("reference");

        // Simulate deposit dates so the average decision time is verifiable: 2 days and 4 days.
        CreditRequest entity1 = creditRequestRepository.findById(id1).orElseThrow();
        entity1.setCreatedAt(LocalDateTime.now().minusDays(2));
        creditRequestRepository.save(entity1);
        CreditRequest entity2 = creditRequestRepository.findById(id2).orElseThrow();
        entity2.setCreatedAt(LocalDateTime.now().minusDays(4));
        creditRequestRepository.save(entity2);
        reset(kafkaTemplate);
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        // Reject without a motif -> 400, no event
        mockMvc.perform(asAdvisor(patch("/api/credits/{id}/reject", id2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"\"}"))
                .andExpect(status().isBadRequest());

        // Approve request 1 (advisor name should default to the Keycloak name claim)
        mockMvc.perform(asAdvisor(patch("/api/credits/{id}/approve", id1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Dossier conforme\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.advisorName").value("Conseiller Ebank"))
                .andExpect(jsonPath("$.advisorComment").value("Dossier conforme"));

        verify(kafkaTemplate).send(
                eq("credit-request-decided"),
                eq(ref1),
                argThat(payload -> payload.contains("\"eventType\":\"CreditRequestDecided\"")
                        && payload.contains("\"reference\":\"" + ref1 + "\"")
                        && payload.contains("\"status\":\"APPROVED\"")
                        && payload.contains("\"advisorComment\":\"Dossier conforme\"")
                        && payload.contains("\"channel\":\"ANGULAR\"")));

        // Reject request 2 with a motif
        mockMvc.perform(asAdvisor(patch("/api/credits/{id}/reject", id2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"advisorName\":\"Nadia\",\"comment\":\"Revenus insuffisants\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.advisorName").value("Nadia"))
                .andExpect(jsonPath("$.advisorComment").value("Revenus insuffisants"));

        verify(kafkaTemplate).send(
                eq("credit-request-decided"),
                eq(ref2),
                argThat(payload -> payload.contains("\"status\":\"REJECTED\"")
                        && payload.contains("\"advisorComment\":\"Revenus insuffisants\"")));

        // A second decision on an already processed request -> 409
        mockMvc.perform(asAdvisor(patch("/api/credits/{id}/approve", id1))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());

        // Statistics: 0 pending, 1 approved, 1 rejected, average decision time = (2 + 4) / 2 = 3 days
        MvcResult statsResult = mockMvc.perform(asAdvisor(get("/api/credits/statistics")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(0))
                .andExpect(jsonPath("$.approved").value(1))
                .andExpect(jsonPath("$.rejected").value(1))
                .andExpect(jsonPath("$.total").value(2))
                .andReturn();
        Map<String, Object> stats = readMap(statsResult);
        assertThat(((Number) stats.get("averageDecisionDays")).doubleValue()).isCloseTo(3.0, within(0.05));

        // Statistics period filter on deposit date: request 2 was deposited 4 days ago,
        // request 1 was deposited 2 days ago -> [5 days ago .. 3 days ago] only includes request 2.
        String from = LocalDateTime.now().minusDays(5).toLocalDate().toString();
        String to = LocalDateTime.now().minusDays(3).toLocalDate().toString();
        MvcResult filteredResult = mockMvc.perform(asAdvisor(get("/api/credits/statistics"))
                        .param("from", from).param("to", to))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.rejected").value(1))
                .andReturn();
        Map<String, Object> filtered = readMap(filteredResult);
        assertThat(((Number) filtered.get("averageDecisionDays")).doubleValue()).isCloseTo(4.0, within(0.05));
    }

    // ------------------------------------------------------------------ Telegram association + submission

    @Test
    void telegramAssociationFromAuthenticatedAngularSessionThenTelegramSubmission() throws Exception {
        // 1. Authenticated client generates a temporary association code from Angular
        MvcResult codeResult = mockMvc.perform(asClient1(post("/api/telegram/association-code")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.botUsername").value("Ebank004bot"))
                .andReturn();
        Map<String, Object> codeBody = readMap(codeResult);
        String code = (String) codeBody.get("code");
        assertThat(code).hasSize(8);
        assertThat((String) codeBody.get("deepLink")).isEqualTo("https://t.me/Ebank004bot?start=" + code);
        assertThat(codeBody.get("expiresAt")).isNotNull();

        // 2. Internal bot endpoint requires the bot API key
        mockMvc.perform(post("/api/internal/telegram/associate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"telegramUserId\":555001}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/internal/telegram/associate")
                        .header("X-Bot-Api-Key", "wrong-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"telegramUserId\":555001}"))
                .andExpect(status().isUnauthorized());

        // 3. Telegram bot associates the telegramUserId using the code
        mockMvc.perform(post("/api/internal/telegram/associate")
                        .header("X-Bot-Api-Key", BOT_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code.toLowerCase() + "\",\"telegramUserId\":555001}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Chaimae"))
                .andExpect(jsonPath("$.email").value("Chaimae@gmail.com"));

        // The code is single-use
        mockMvc.perform(post("/api/internal/telegram/associate")
                        .header("X-Bot-Api-Key", BOT_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"telegramUserId\":555002}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("déjà été utilisé")));

        // Angular sees the linked status; another client does not
        mockMvc.perform(asClient1(get("/api/telegram/status")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linked").value(true))
                .andExpect(jsonPath("$.telegramUserId").value(555001))
                .andExpect(jsonPath("$.customerName").value("Chaimae"));
        mockMvc.perform(asClient2(get("/api/telegram/status")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linked").value(false));

        // 4. The bot submits the confirmed credit request using ONLY the telegramUserId
        MvcResult createdResult = mockMvc.perform(post("/api/internal/credits/telegram")
                        .header("X-Bot-Api-Key", BOT_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telegramUserId\":555001,\"amount\":50000,\"durationMonths\":36}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.customerName").value("Chaimae"))
                .andExpect(jsonPath("$.source").value("TELEGRAM"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.reference").value(org.hamcrest.Matchers.matchesPattern("CR-\\d{4}-\\d{3}")))
                .andReturn();
        Map<String, Object> created = readMap(createdResult);
        String reference = (String) created.get("reference");

        verify(kafkaTemplate).send(
                eq("credit-request-created"),
                eq(reference),
                argThat(payload -> payload.contains("\"eventType\":\"CreditRequestCreated\"")
                        && payload.contains("\"channel\":\"TELEGRAM\"")
                        && payload.contains("\"clientId\":\"1\"")));

        // The same request is visible both to the client space and to the Telegram /mycredits endpoint
        mockMvc.perform(asClient1(get("/api/credits/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reference").value(reference));
        mockMvc.perform(get("/api/internal/credits/telegram/555001").header("X-Bot-Api-Key", BOT_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reference").value(reference));

        // A Telegram user that is not associated cannot submit a credit request
        mockMvc.perform(post("/api/internal/credits/telegram")
                        .header("X-Bot-Api-Key", BOT_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telegramUserId\":999999,\"amount\":50000,\"durationMonths\":36}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("pas associé")));

        // 5. Expired code is rejected
        MvcResult secondCodeResult = mockMvc.perform(asClient1(post("/api/telegram/association-code")))
                .andExpect(status().isCreated()).andReturn();
        String secondCode = (String) readMap(secondCodeResult).get("code");
        TelegramAssociationCode stored = associationCodeRepository.findByCode(secondCode).orElseThrow();
        stored.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        associationCodeRepository.save(stored);
        mockMvc.perform(post("/api/internal/telegram/associate")
                        .header("X-Bot-Api-Key", BOT_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + secondCode + "\",\"telegramUserId\":555003}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("expiré")));

        // 6. Unlink from Angular removes the association
        mockMvc.perform(asClient1(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/telegram/association")))
                .andExpect(status().isNoContent());
        mockMvc.perform(asClient1(get("/api/telegram/status")))
                .andExpect(jsonPath("$.linked").value(false));
        mockMvc.perform(get("/api/internal/credits/telegram/555001").header("X-Bot-Api-Key", BOT_KEY))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> createCredit(java.util.function.Function<MockHttpServletRequestBuilder, MockHttpServletRequestBuilder> auth,
                                             double amount, int duration) throws Exception {
        MvcResult result = mockMvc.perform(auth.apply(post("/api/credits"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":" + amount + ",\"durationMonths\":" + duration + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return readMap(result);
    }

    private MockHttpServletRequestBuilder asClient1(MockHttpServletRequestBuilder builder) {
        return builder.with(jwt()
                .jwt(j -> j.subject("kc-client-1")
                        .claim("email", "Chaimae@gmail.com")
                        .claim("customer_id", "1")
                        .claim("preferred_username", "client1")
                        .claim("realm_access", Map.of("roles", List.of("ROLE_CLIENT"))))
                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT")));
    }

    private MockHttpServletRequestBuilder asClient2(MockHttpServletRequestBuilder builder) {
        return builder.with(jwt()
                .jwt(j -> j.subject("kc-client-2")
                        .claim("email", "halima@gmail.com")
                        .claim("customer_id", "2")
                        .claim("preferred_username", "client2")
                        .claim("realm_access", Map.of("roles", List.of("ROLE_CLIENT"))))
                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT")));
    }

    private MockHttpServletRequestBuilder asAdvisor(MockHttpServletRequestBuilder builder) {
        return builder.with(jwt()
                .jwt(j -> j.subject("kc-advisor-1")
                        .claim("email", "conseiller@ebank.ma")
                        .claim("preferred_username", "conseiller1")
                        .claim("name", "Conseiller Ebank")
                        .claim("realm_access", Map.of("roles", List.of("ROLE_CONSEILLER"))))
                .authorities(new SimpleGrantedAuthority("ROLE_CONSEILLER")));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readMap(MvcResult result) throws Exception {
        return objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
    }
}
