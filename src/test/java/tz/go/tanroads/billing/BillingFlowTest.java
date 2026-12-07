package tz.go.tanroads.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.Fund;
import tz.go.tanroads.billing.repo.CustomerRepository;
import tz.go.tanroads.billing.domain.Customer;
import tz.go.tanroads.billing.service.*;

/** End-to-end billing rules against a real PostgreSQL (needs Docker for Testcontainers). */
@SpringBootTest(properties = "app.demo-data=false")
@AutoConfigureMockMvc
@Testcontainers
class BillingFlowTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration
    static class FixedClock {
        @Bean @Primary
        Clock testClock() { return Clock.fixed(TODAY.atStartOfDay(ZoneId.of("Africa/Dar_es_Salaam")).toInstant(), ZoneId.of("Africa/Dar_es_Salaam")); }
    }

    @Autowired BillingService billing;
    @Autowired PaymentService payments;
    @Autowired CatalogueService catalogue;
    @Autowired CustomerRepository customers;
    @Autowired MockMvc mvc;

    private Long customer(String tin) {
        return customers.findByTin(tin).orElseGet(() -> customers.save(
                new Customer(tin, "Test Customer " + tin, "Company", "Dodoma", "+255 700 000 000", null))).getId();
    }

    @Test
    void billIsPricedFromTariffAndGetsControlNumber() {
        BillDto b = billing.createBill(new BillRequest(customer("900-000-001"), TODAY, "Permit X",
                List.of(new BillLineRequest("RR-01", "Urban", new BigDecimal("10"), "Billboard 10 m2"),
                        new BillLineRequest("RR-07", "Standard", BigDecimal.ONE, null))), "maker");

        assertThat(b.total()).isEqualByComparingTo("500000");          // 10 x 40,000 + 100,000
        assertThat(b.controlNumber()).startsWith("9912").hasSize(12);
        assertThat(b.dueDate()).isEqualTo(TODAY.plusDays(30));         // longest due period of the lines
        assertThat(b.status()).isEqualTo("ISSUED");
        assertThat(b.lines()).extracting(BillLineDto::tariffVersion).containsOnly(1);
    }

    @Test
    void gepgPaymentSettlesBillAndIsIdempotent() {
        BillDto b = billing.createBill(new BillRequest(customer("900-000-002"), TODAY, null,
                List.of(new BillLineRequest("MX-01", "Gravel", new BigDecimal("100"), null))), "maker");
        var notice = new GepgPaymentNotice(b.controlNumber(), new BigDecimal("200000"), "R-TEST-1", "Bank", TODAY);

        payments.recordGepgPayment(notice, "gepg");
        payments.recordGepgPayment(notice, "gepg");                    // GePG resends: no double count

        BillDto after = billing.get(b.billNo());
        assertThat(after.payments()).hasSize(1);
        assertThat(after.status()).isEqualTo("PAID");
    }

    @Test
    void suspendedOrSystemSubSourcesCannotBeBilled() {
        Long c = customer("900-000-003");
        assertThatThrownBy(() -> billing.createBill(new BillRequest(c, TODAY, null,
                List.of(new BillLineRequest("OT-04", "Light vehicle", BigDecimal.ONE, null))), "maker"))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("SUSPENDED");
        assertThatThrownBy(() -> billing.createBill(new BillRequest(c, TODAY, null,
                List.of(new BillLineRequest("AL-03", "Per month overdue", BigDecimal.ONE, null))), "maker"))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void makerCannotApproveOwnSubSourceButCheckerCan() {
        SubSourceDto s = catalogue.createSubSource("RR", new NewSubSourceRequest("Digital billboard", "m² per year",
                "Annual", 30, Fund.OWN_SOURCE, "GN test", null, false,
                List.of(new RateDto("Urban", new BigDecimal("90000")))), "maker");
        assertThat(s.code()).isEqualTo("RR-09");
        assertThat(s.status()).isEqualTo("PENDING_APPROVAL");

        assertThatThrownBy(() -> catalogue.approveSubSource(s.code(), "maker"))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Maker-checker");

        SubSourceDto approved = catalogue.approveSubSource(s.code(), "checker");
        assertThat(approved.status()).isEqualTo("ACTIVE");
        assertThat(approved.tariffs().get(0).status()).isEqualTo("APPROVED");
    }

    @Test
    void approvingNewTariffClosesPreviousVersion() {
        LocalDate from = LocalDate.of(2027, 1, 1);
        catalogue.addTariffVersion("MX-02", new NewTariffRequest("GN new", from,
                List.of(new RateDto("Sand", new BigDecimal("3000")))), "maker");
        SubSourceDto s = catalogue.approveTariff("MX-02", 2, "checker");

        assertThat(s.tariffs().get(0).effectiveTo()).isEqualTo(from.minusDays(1));
        assertThat(s.tariffs().get(1).status()).isEqualTo("APPROVED");
        // a bill dated today still uses version 1
        BillDto b = billing.createBill(new BillRequest(customer("900-000-004"), TODAY, null,
                List.of(new BillLineRequest("MX-02", "Sand", BigDecimal.TEN, null))), "maker");
        assertThat(b.lines().get(0).tariffVersion()).isEqualTo(1);
        assertThat(b.total()).isEqualByComparingTo("25000");
    }

    @Test
    void latePenaltyAddedOnceToOverdueOverloadBill() {
        BillDto b = billing.createBill(new BillRequest(customer("900-000-005"), TODAY.minusDays(50), "Ticket",
                List.of(new BillLineRequest("AL-01", "Axle overload", new BigDecimal("4000"), null))), "maker");
        assertThat(b.status()).isEqualTo("OVERDUE");                   // due 14 days after bill date

        BillDto withPenalty = billing.applyLatePenalty(b.billNo(), "maker");
        // 1,000,000 unpaid x 2% x 2 started months (36 days overdue)
        assertThat(withPenalty.total()).isEqualByComparingTo("1040000");
        assertThatThrownBy(() -> billing.applyLatePenalty(b.billNo(), "maker"))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @WithMockUser(username = "maker", roles = "MAKER")
    void makerRoleCannotApproveThroughApi() throws Exception {
        mvc.perform(post("/api/sub-sources/RR-01/approve").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    void gepgCallbackRejectsWrongToken() throws Exception {
        mvc.perform(post("/api/gepg/callback").header("X-GePG-Token", "wrong")
                        .contentType("application/json")
                        .content("{\"controlNumber\":\"991200000001\",\"amount\":1,\"receiptNo\":\"X\"}"))
                .andExpect(status().isUnauthorized());
    }
}
