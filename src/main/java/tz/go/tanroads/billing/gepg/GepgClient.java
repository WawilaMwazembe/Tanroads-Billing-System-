package tz.go.tanroads.billing.gepg;

import tz.go.tanroads.billing.domain.Bill;

/**
 * Port to the Government e-Payment Gateway. The real adapter submits signed bill XML to GePG
 * and receives the control number (often asynchronously). Payments come back through
 * {@code POST /api/gepg/callback}.
 */
public interface GepgClient {
    /** Registers a new bill and returns its control number. */
    String requestControlNumber(Bill bill);

    /** Tells GePG the bill amount changed (e.g. a late penalty was added). */
    void updateBill(Bill bill);

    /** Tells GePG the bill was cancelled so the control number stops accepting payments. */
    void cancelBill(Bill bill);
}
