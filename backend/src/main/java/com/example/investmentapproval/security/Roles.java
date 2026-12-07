package com.example.investmentapproval.security;

/** Role names. Spring Security stores them as authorities with the {@code ROLE_} prefix. */
public final class Roles {

    public static final String REQUESTER = "REQUESTER";
    public static final String APPROVER = "APPROVER";

    private Roles() {
    }
}
