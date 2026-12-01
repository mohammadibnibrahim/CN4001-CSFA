package com.csfa.csfa.model;

import com.csfa.csfa.util.Money;
import com.csfa.csfa.util.Validators;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class Payment {

    public static final String CAT_SESSION = "SESSION";
    public static final String CAT_CLASS = "CLASS";
    public static final String CAT_SEMESTER = "SEMESTER";

    public static final String ST_PENDING = "PENDING";
    public static final String ST_VERIFIED = "VERIFIED";
    public static final String ST_REJECTED = "REJECTED";

    private final long id;
    private final long studentId;
    private final String studentName;
    private final String category;
    private final String method;
    private final long amountMinor;
    private final String referenceId;
    private final String status;
    private final String note;
    private final long createdAt;
    private final long verifiedAt;

    public Payment(long id, long studentId, String studentName, String category, String method,
                   long amountMinor, String referenceId, String status,
                   String note, long createdAt, long verifiedAt) {
        this.id = id;
        this.studentId = studentId;
        this.studentName = studentName;
        this.category = category;
        this.method = method;
        this.amountMinor = amountMinor;
        this.referenceId = referenceId;
        this.status = status;
        this.note = note;
        this.createdAt = createdAt;
        this.verifiedAt = verifiedAt;
    }

    public long getId() { return id; }
    public long getStudentId() { return studentId; }
    public String getStudentName() { return studentName; }
    public String getCategory() { return category; }
    public String getMethod() { return method; }
    public long getAmountMinor() { return amountMinor; }
    public String getReferenceId() { return referenceId; }
    public String getStatus() { return status; }
    public String getNote() { return note; }
    public long getCreatedAt() { return createdAt; }
    public long getVerifiedAt() { return verifiedAt; }
    public boolean isPending() { return ST_PENDING.equals(status); }
    public boolean isVerified() { return ST_VERIFIED.equals(status); }
    public boolean isRejected() { return ST_REJECTED.equals(status); }

    public String referenceOrDash() {
        return "Cash".equalsIgnoreCase(method) || referenceId == null || referenceId.trim().isEmpty() ? "-" : referenceId;
    }

    public static boolean isValidCategory(String c) {
        return CAT_SESSION.equals(c) || CAT_CLASS.equals(c);
    }

    public static long fixedAmountMinor(String category) {
        if (CAT_CLASS.equals(category)) return 50000L;
        if (CAT_SESSION.equals(category)) return 2600000L;
        throw new IllegalArgumentException("Invalid payment category");
    }

    public static String categoryLabel(String c) {
        if (CAT_SESSION.equals(c)) return "Per session";
        if (CAT_CLASS.equals(c)) return "Per class";
        if (CAT_SEMESTER.equals(c)) return "Per semester";
        return c;
    }

    public String describe(boolean showStudent) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        StringBuilder sb = new StringBuilder();
        if (showStudent) sb.append(Validators.displayNote(studentName)).append('\n');
        sb.append(categoryLabel(category)).append(" · ").append(PaymentMethods.display(method))
                .append(" · ").append(Money.format(amountMinor)).append('\n');
        if (!"Cash".equalsIgnoreCase(method)) {
            sb.append(PaymentMethods.isWallet(method) ? "TRX ID: " : "RefID: ")
                    .append(referenceOrDash()).append('\n');
        }
        String comment = Validators.displayNote(note);
        if (!comment.isEmpty()) sb.append("Student comment: ").append(comment).append('\n');
        sb.append(status).append(" · ").append(f.format(new Date(createdAt)));
        return sb.toString();
    }
}
