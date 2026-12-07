package tz.go.tanroads.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.EventStatus;
import tz.go.tanroads.billing.domain.IntegrationEvent;
import tz.go.tanroads.billing.domain.IntegrationEventType;
import tz.go.tanroads.billing.integration.IntegrationService;
import tz.go.tanroads.billing.integration.SourceSystemService;
import tz.go.tanroads.billing.integration.WebhookDispatcher;
import tz.go.tanroads.billing.repo.IntegrationEventRepository;
import tz.go.tanroads.billing.repo.SourceSystemRepository;
import tz.go.tanroads.billing.service.BusinessRuleException;
import tz.go.tanroads.billing.service.PaymentService;

/** The weighbridge sends charges through the hub; the hub bills, and notifies the weighbridge of payments. */
@SpringBootTest(properties = {"app.demo-data=false", "app.integration.dispatch-interval-ms=3600000"})
@AutoConfigureMockMvc
@Testcontainers
class WeighbridgeIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired SourceSystemService sourceSystems;
    @Autowired SourceSystemRepository systemRepo;
    @Autowired IntegrationService integration;
    @Autowired PaymentService payments;
    @Autowired IntegrationEventRepository events;
    @Autowired WebhookDispatcher dispatcher;
    @Autowired TransactionTemplate tx;

    static String apiKey;

    @BeforeEach
    void registerWeighbridge() {
        if (systemRepo.findByCode("WBTEST").isEmpty()) {
            apiKey = sourceSystems.register(new NewSourceSystemRequest("WBTEST", "Weighbridge (test)",
                    "https://weighbridge.example/hook", List.of("AL-01", "AL-02")), "checker").apiKey();
        }
    }

    private static String charge(String ref, String subSource, String rateClass, int qty) {
        return """
            {"externalRef":"%s","payer":{"tin":"555-000-111","name":"Test Haulage Ltd","phone":"+255 700 111 222"},
             "itemRef":"Ticket %s","lines":[{"subSourceCode":"%s","rateClass":"%s","quantity":%d,"description":"T 100 ABC"}]}
            """.formatted(ref, ref, subSource, rateClass, qty);
    }

    @Test
    void chargeIsBilledOnceEvenWhenSentTwice() throws Exception {
        String body = charge("TKT-1001", "AL-01", "Axle overload", 2000);
        mvc.perform(post("/api/integration/v1/charges").header("X-Api-Key", apiKey)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(500000.0))          // 2,000 kg x 250
                .andExpect(jsonPath("$.controlNumber").exists())
                .andExpect(jsonPath("$.duplicate").value(false));

        mvc.perform(post("/api/integration/v1/charges").header("X-Api-Key", apiKey)
                        .contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));

        mvc.perform(get("/api/integration/v1/charges/TKT-1001").header("X-Api-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ISSUED"));
    }

    @Test
    void stationAssessedAmountIsAcceptedDuringMigration() {
        ChargeResponse r = integration.submit("WBTEST", new ChargeRequest("TKT-1002",
                new PayerDto("555-000-112", "Assessed Ltd", null, null, null, null), LocalDate.now(), null,
                List.of(new BillLineRequest("AL-01", "Station-assessed fee (TZS)", new BigDecimal("731500"), null))));
        assertThat(r.total()).isEqualByComparingTo("731500");
    }

    @Test
    void weighbridgeCannotBillOtherSubSources() {
        assertThatThrownBy(() -> integration.submit("WBTEST", new ChargeRequest("TKT-1003",
                new PayerDto("555-000-113", "Other Ltd", null, null, null, null), null, null,
                List.of(new BillLineRequest("RR-01", "Urban", BigDecimal.ONE, null)))))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("not allowed");
    }

    @Test
    void requestsWithoutValidKeyAreRejected() throws Exception {
        mvc.perform(post("/api/integration/v1/charges").contentType("application/json")
                        .content(charge("TKT-1004", "AL-01", "Axle overload", 1)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/integration/v1/charges").header("X-Api-Key", "wrong")
                        .contentType("application/json").content(charge("TKT-1004", "AL-01", "Axle overload", 1)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void paymentQueuesNotificationAndFailedDeliveryIsRetried() {
        ChargeResponse r = integration.submit("WBTEST", new ChargeRequest("TKT-1005",
                new PayerDto("555-000-114", "Paying Ltd", null, null, null, null), null, null,
                List.of(new BillLineRequest("AL-02", "Abnormal load", BigDecimal.ONE, null))));
        payments.recordGepgPayment(new GepgPaymentNotice(r.controlNumber(), r.total(), "R-TKT-1005", "Bank", null), "gepg");

        IntegrationEvent e = tx.execute(s -> events.findTop100ByOrderByIdDesc().stream()
                .filter(x -> x.getEventType() == IntegrationEventType.PAYMENT_RECEIVED)
                .filter(x -> x.getPayload().contains("TKT-1005")).findFirst().orElseThrow());
        assertThat(e.getPayload()).contains("\"status\":\"PAID\"").contains("R-TKT-1005");

        dispatcher.dispatch();   // weighbridge.example does not resolve, so delivery fails and is rescheduled
        IntegrationEvent after = events.findById(e.getId()).orElseThrow();
        assertThat(after.getAttempts()).isEqualTo(1);
        assertThat(after.getStatus()).isEqualTo(EventStatus.PENDING);
        assertThat(after.getLastError()).isNotBlank();
    }
}
