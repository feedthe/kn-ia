package com.example.investmentapproval.security;

/** Role names. Spring Security stores them as authorities with the {@code ROLE_} prefix. */
public final class Roles {

    public static final String REQUESTER = "REQUESTER";
    public static final String APPROVER = "APPROVER";
    /** Operators: may read metrics and other non-public actuator endpoints. No extra access to business data. */
    public static final String OPS = "OPS";

    private Roles() {
    }
}
