package com.example.gameflix.model;

/**
 * Account roles shared by persistence, token issuance, and the Spring Security
 * authorization rules. The enum name is stored on the account and placed in the signed
 * token's role claim.
 */
public enum Role {

    /**
     * Default role assigned during public registration. Customer-only operations include
     * enrollment and payment-method management.
     */
    CUSTOMER,

    /** Grants access to catalog and plan management through the administrative API rules. */
    ADMIN
}