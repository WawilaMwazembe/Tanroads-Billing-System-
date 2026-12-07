package tz.go.tanroads.billing.config;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tz.go.tanroads.billing.api.*;
import tz.go.tanroads.billing.domain.Customer;
import tz.go.tanroads.billing.domain.ReconStatus;
import tz.go.tanroads.billing.repo.CustomerRepository;
import tz.go.tanroads.billing.repo.PaymentRepository;
import tz.go.tanroads.billing.repo.SourceSystemRepository;
import tz.go.tanroads.billing.integration.IntegrationService;
import tz.go.tanroads.billing.integration.SourceSystemService;
import tz.go.tanroads.billing.service.BillingService;
import tz.go.tanroads.billing.service.PaymentService;

/**
 * Loads fictional customers, bills and payments so the screens have something to show.
 * Runs only when app.demo-data=true and the customer table is empty. Switch it off for real data.
 */
@Component
@ConditionalOnProperty(name = "app.demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final CustomerRepository customers;
    private final PaymentRepository payments;
    private final BillingService billing;
    private final PaymentService paymentService;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final SourceSystemRepository sourceSystems;
    private final SourceSystemService sourceSystemService;
    private final IntegrationService integration;

    /** Demo weighbridge credentials, documented in the README. Never use these outside a test environment. */
    public static final String DEMO_WEIGHBRIDGE_KEY = "demo-weighbridge-key-change-me";
    public static final String DEMO_WEBHOOK_SECRET = "demo-webhook-secret-change-me";

    public DemoDataSeeder(CustomerRepository customers, PaymentRepository payments, BillingService billing,
                          PaymentService paymentService, TransactionTemplate tx, Clock clock,
                          SourceSystemRepository sourceSystems, SourceSystemService sourceSystemService,
                          IntegrationService integration) {
        this.customers = customers; this.payments = payments; this.billing = billing;
        this.paymentService = paymentService; this.tx = tx; this.clock = clock;
        this.sourceSystems = sourceSystems; this.sourceSystemService = sourceSystemService;
        this.integration = integration;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate t = LocalDate.now(clock);
        if (sourceSystems.count() == 0) {
            sourceSystemService.registerWithKnownSecrets(new NewSourceSystemRequest("WBMS",
                    "Weighbridge Management System", null, List.of("AL-01", "AL-02")),
                    DEMO_WEIGHBRIDGE_KEY, DEMO_WEBHOOK_SECRET, "system");
            log.warn("Demo source system WBMS registered with API key '{}'. Replace it before real use.", DEMO_WEIGHBRIDGE_KEY);
        }
        if (customers.count() > 0) return;
        tx.executeWithoutResult(s -> seed(t));
        log.info("Demo data loaded (fictional customers, bills and payments)");
    }

    private void seed(LocalDate t) {
        Customer kilimo = customers.save(new Customer("100-234-511", "Kilimo Outdoor Media Ltd", "Company", "Dar es Salaam", "+255 754 000 101", "billing@kilimo.example"));
        Customer pwani = customers.save(new Customer("112-908-332", "Pwani Fibre Networks Ltd", "Company", "Pwani", "+255 754 000 102", "accounts@pwani.example"));
        Customer mzizima = customers.save(new Customer("109-445-871", "Mzizima Haulage Co.", "Company", "Dar es Salaam", "+255 754 000 103", null));
        Customer ruvuma = customers.save(new Customer("121-660-219", "Ruvuma Builders Ltd", "Company", "Ruvuma", "+255 754 000 104", null));
        Customer lake = customers.save(new Customer("118-302-774", "Lake Zone Contractors Ltd", "Company", "Mwanza", "+255 754 000 105", null));
        Customer juma = customers.save(new Customer("135-019-650", "Juma Hassan", "Individual", "Morogoro", "+255 754 000 106", null));
        Customer kusini = customers.save(new Customer("127-551-093", "Kusini Petroleum Ltd", "Company", "Mtwara", "+255 754 000 107", null));

        String b;
        b = bill(kilimo, t.minusDays(155), "Permit RR/DSM/0142", line("RR-01", "Urban prime", 72, "Billboard BB-DSM-0142, Morogoro Rd km 4+200, 2 faces x 36 m2"));
        pay(b, null, t.minusDays(140), "Bank (CRDB)");
        b = bill(pwani, t.minusDays(117), "Wayleave WL/PWN/0031",
                line("RR-02", "Rural", 18500, "Fibre duct Chalinze-Segera, LHS, 18.5 km"),
                line("RR-03", "Trunk road", 3, "Road crossings at km 12+100, 33+450, 61+020"));
        pay(b, null, t.minusDays(96), "Bank (NMB)");
        b = bill(mzizima, t.minusDays(54), "Weighbridge ticket VGZ-77812", line("AL-01", "Axle overload", 3400, "T 512 DKL, Vigwaza weighbridge"));
        b = bill(mzizima, t.minusDays(15), "Weighbridge ticket MKS-40177", line("AL-01", "Gross mass overload", 5200, "T 309 EFA, Mikese weighbridge"));
        b = bill(lake, t.minusDays(80), "Lab request CML-MZA-0418",
                line("MT-01", "CBR", 12, "12 samples, Usagara-Kisesa road"),
                line("MT-01", "Grading", 12, "12 samples"),
                line("MT-06", "Per trip", 2, "Field trips"));
        pay(b, null, t.minusDays(67), "Mobile money (M-Pesa)");
        b = bill(ruvuma, t.minusDays(34), "Extraction permit EX/RVM/007", line("MX-01", "Gravel", 4200, "Borrow pit BP-RV-07, monthly return"));
        pay(b, new BigDecimal("4200000"), t.minusDays(17), "Bank (NBC)");
        b = bill(kusini, t.minusDays(9), "Permit RR/MTW/0019",
                line("RR-05", "Commercial or filling station", 1, "Filling station access, Mtwara-Masasi Rd km 22+650"),
                line("RR-07", "Standard", 1, "Application and inspection"));
        b = bill(juma, t.minusDays(68), "Inspection INS/MRG/112", line("RR-08", "Assessed amount", 850000, "Kiosk in road reserve, Morogoro-Dodoma Rd km 8+300"));
        b = bill(pwani, t.minusDays(6), "Works permit WP/DSM/0277", line("RR-04", "Paved surface", 46, "Road cuts for duct crossings, Bagamoyo Rd"));
        b = bill(lake, t.minusDays(3), "Submission DR/MZA/044", line("OT-02", "Standard review", 1, "Access road drawings review"));
        b = bill(kilimo, t.minusDays(109), "Permit RR/DSM/0207", line("RR-01", "Urban", 48, "Billboard BB-DSM-0207, Bagamoyo Rd km 9+800"));
        pay(b, null, t.minusDays(83), "Bank (CRDB)");
        b = bill(ruvuma, t.minusDays(66), "Incident DR/RVM/015", line("DR-01", "Assessed amount", 6400000, "Guardrail damage, Songea-Njombe Rd km 41+100"));
        pay(b, new BigDecimal("3000000"), t.minusDays(27), "Bank (NMB)");
        b = bill(mzizima, t.minusDays(120), "Permit ABN/0388", line("AL-02", "Abnormal load", 1, "Transformer, Dar es Salaam-Morogoro"));
        pay(b, null, t.minusDays(119), "Bank (CRDB)");

        // a charge that arrived from the weighbridge through the integration API
        integration.submit("WBMS", new ChargeRequest("VGZ-2026-118204",
                new PayerDto("109-445-871", "Mzizima Haulage Co.", "Company", "Dar es Salaam", "+255 754 000 103", null),
                t.minusDays(2), "Weighbridge ticket VGZ-2026-118204",
                List.of(line("AL-01", "Axle overload", 2600, "T 777 DXC, Vigwaza weighbridge, axle 3 over by 2,600 kg"))));

        payments.findByReconStatus(ReconStatus.UNMATCHED).stream()
                .filter(p -> p.getPaidOn().isBefore(t.minusDays(1)))
                .forEach(p -> p.setReconStatus(ReconStatus.RECONCILED));
    }

    private String bill(Customer c, LocalDate date, String item, BillLineRequest... lines) {
        return billing.createBill(new BillRequest(c.getId(), date, item, List.of(lines)), "maker").billNo();
    }

    private static BillLineRequest line(String sub, String cls, long qty, String desc) {
        return new BillLineRequest(sub, cls, BigDecimal.valueOf(qty), desc);
    }

    private void pay(String billNo, BigDecimal amount, LocalDate paidOn, String channel) {
        BillDto b = billing.get(billNo);
        BigDecimal amt = amount != null ? amount : b.balance();
        String receipt = "GPG" + billNo.substring(billNo.lastIndexOf('-') + 1);
        paymentService.recordGepgPayment(new GepgPaymentNotice(b.controlNumber(), amt, receipt, channel, paidOn), "gepg");
    }
}
