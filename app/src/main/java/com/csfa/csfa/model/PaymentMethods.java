package com.csfa.csfa.model;

public final class PaymentMethods {

    public static final String CASH = "Cash";
    public static final String INSTAPAY = "InstaPay";
    public static final String VODAFONE = "Vodafone Cash";

    private static final String LEGACY_WALLET_PREFIX = "Wallet - ";

    private PaymentMethods() {}

    public static boolean isValid(String stored) {
        return CASH.equals(stored) || INSTAPAY.equals(stored) || VODAFONE.equals(stored);
    }

    public static boolean isCash(String stored) { return CASH.equals(stored); }

    public static boolean isWallet(String stored) {
        return VODAFONE.equals(stored) || (stored != null && stored.startsWith(LEGACY_WALLET_PREFIX));
    }

    public static boolean needsReference(String stored) { return !isCash(stored); }

    public static String referenceLabel(String stored) {
        if (isWallet(stored)) return "TRX ID";
        if (INSTAPAY.equals(stored)) return "Ref#";
        return "Ref";
    }

    public static String display(String stored) {
        if (stored != null && stored.startsWith(LEGACY_WALLET_PREFIX)) {
            return stored.substring(LEGACY_WALLET_PREFIX.length());
        }
        return stored;
    }
}
