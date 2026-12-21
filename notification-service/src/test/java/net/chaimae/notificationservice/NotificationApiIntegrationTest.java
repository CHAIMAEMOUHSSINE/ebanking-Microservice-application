package net.chaimae.notificationservice;

import net.chaimae.notificationservice.client.CustomerClient;
import net.chaimae.notificationservice.dto.CreditEvent;
import net.chaimae.notificationservice.dto.CustomerDto;
import net.chaimae.notificationservice.repository.NotificationRepository;
import net.chaimae.notificationservice.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notif-api-test;DB_CLOSE_DELAY=-1",
        "spring.kafka.listener.auto-startup=false",
        "ebank.kafka.auto-create-topics=false",
        "spring.kafka.admin.auto-create=false"
})
@AutoConfigureMockMvc
class NotificationApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationService notificationService;

    @MockitoBean
    private CustomerClient customerClient;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        when(customerClient.findByEmail("chaimae@gmail.com"))
                .thenReturn(new CustomerDto(1L, "Chaimae", "Chaimae@gmail.com"));
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/notifications/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void advisorCannotAccessClientNotificationsEndpoint() throws Exception {
        mockMvc.perform(asAdvisor(get("/api/notifications/me"))).andExpect(status().isForbidden());
    }

    @Test
    void clientOnlySeesOwnNotificationsAndDuplicateEventsAreStoredOnce() throws Exception {
        // Same decision event delivered twice -> only one notification stored (unique eventId)
        CreditEvent event1 = decidedEvent("evt-001", 1L, "1", "CR-2026-001", "APPROVED", null);
        assertThat(notificationService.handleCreditEvent(event1)).isTrue();
        assertThat(notificationService.handleCreditEvent(event1)).isFalse();
        assertThat(notificationService.handleCreditEvent(decidedEvent("evt-002", 2L, "2", "CR-2026-002", "REJECTED", "Revenus insuffisants"))).isTrue();
        assertThat(notificationRepository.count()).isEqualTo(2);

        mockMvc.perform(asClient1(get("/api/notifications/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].eventId").value("evt-001"))
                .andExpect(jsonPath("$[0].reference").value("CR-2026-001"))
                .andExpect(jsonPath("$[0].decision").value("APPROVED"))
                .andExpect(jsonPath("$[0].message").value(containsString("acceptée")))
                .andExpect(jsonPath("$[0].customerId").value(1));

        // Client 2 only sees the rejection notification, with the advisor's motif
        mockMvc.perform(asClient2(get("/api/notifications/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reference").value("CR-2026-002"))
                .andExpect(jsonPath("$[0].decision").value("REJECTED"))
                .andExpect(jsonPath("$[0].advisorComment").value("Revenus insuffisants"))
                .andExpect(jsonPath("$[0].message").value(containsString("Motif : Revenus insuffisants")));
    }

    @Test
    void clientWithoutCustomerIdClaimFallsBackToVerifiedEmail() throws Exception {
        notificationService.handleCreditEvent(decidedEvent("evt-010", 1L, "1", "CR-2026-010", "APPROVED", null));

        MockHttpServletRequestBuilder request = get("/api/notifications/me")
                .with(jwt().jwt(j -> j.subject("kc-client-1")
                                .claim("email", "chaimae@gmail.com")
                                .claim("preferred_username", "client1")
                                .claim("realm_access", Map.of("roles", List.of("ROLE_CLIENT"))))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT")));

        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reference").value("CR-2026-010"));
    }

    private CreditEvent decidedEvent(String eventId, Long customerId, String clientId, String reference,
                                     String status, String comment) {
        return new CreditEvent(eventId, "CreditRequestDecided", reference, 1L, clientId, customerId,
                "Client", new BigDecimal("50000.00"), 36, "PERSONAL", "Achat", "ANGULAR",
                status, "Nadia", comment, "2026-12-17T11:00:00", "2026-12-16T10:00:00", "2026-12-17T11:00:00");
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
                        .claim("realm_access", Map.of("roles", List.of("ROLE_CONSEILLER"))))
                .authorities(new SimpleGrantedAuthority("ROLE_CONSEILLER")));
    }
}
