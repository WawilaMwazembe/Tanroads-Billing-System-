package tz.go.tanroads.billing.gepg;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tz.go.tanroads.billing.domain.Bill;

/** Stand-in for GePG: issues a 12-digit control number derived from the bill id. Replace for production. */
@Component
public class MockGepgClient implements GepgClient {
    private static final Logger log = LoggerFactory.getLogger(MockGepgClient.class);

    @Override
    public String requestControlNumber(Bill bill) {
        String cn = "9912" + String.format("%08d", bill.getId());
        log.info("[mock GePG] bill {} registered, control number {}", bill.getBillNo(), cn);
        return cn;
    }

    @Override
    public void updateBill(Bill bill) {
        log.info("[mock GePG] bill {} amount updated to {}", bill.getBillNo(), bill.getTotalAmount());
    }

    @Override
    public void cancelBill(Bill bill) {
        log.info("[mock GePG] bill {} cancelled", bill.getBillNo());
    }
}
