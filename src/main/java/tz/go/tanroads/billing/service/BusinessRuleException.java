package tz.go.tanroads.billing.service;

/** A request that is well-formed but breaks a billing rule (e.g. no tariff in force, maker approving own entry). */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) { super(message); }
}
