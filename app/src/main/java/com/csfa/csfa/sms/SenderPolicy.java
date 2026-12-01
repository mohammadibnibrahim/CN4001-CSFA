package com.csfa.csfa.sms;

public final class SenderPolicy {
    public static final String QNB_EGYPT = "QNB EGYPT";
    public static final String VF_CASH = "VF-CASH";
    public static final String VFCASH = "VFCASH";
    public static final String VF_CASH_SPACE = "VF CASH";

    private SenderPolicy() {}

    public static boolean isTrusted(String sender) {
        return QNB_EGYPT.equals(sender)
                || VF_CASH.equals(sender)
                || VFCASH.equals(sender)
                || VF_CASH_SPACE.equals(sender);
    }
}
