package com.csfa.csfa.util;
import com.csfa.csfa.model.Payment;
import java.util.Locale;

public final class PaymentFilter {
    private PaymentFilter() {}
    public static boolean matches(Payment p, int category, int status, String name) {
        if (category == 1 && !Payment.CAT_CLASS.equals(p.getCategory())) return false;
        if (category == 2 && !Payment.CAT_SESSION.equals(p.getCategory())) return false;
        if (status == 1 && !p.isVerified()) return false;
        if (status == 2 && !p.isPending()) return false;
        if (status == 3 && !p.isRejected()) return false;
        String q = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        return q.isEmpty() || (p.getStudentName() != null && p.getStudentName().toLowerCase(Locale.ROOT).contains(q));
    }
}
