package com.csfa.csfa.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.csfa.csfa.model.Payment;
import com.csfa.csfa.model.PaymentMethods;
import com.csfa.csfa.model.User;
import com.csfa.csfa.security.Session;
import com.csfa.csfa.sms.SenderPolicy;
import com.csfa.csfa.sms.SmsParser;
import com.csfa.csfa.sms.SmsReader;
import com.csfa.csfa.util.Money;
import com.csfa.csfa.util.Validators;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PaymentRepository {

    private static final String COLS = "id, student_id, student_name, category, method, amount_minor,"
            + " reference_id, status, note, created_at, verified_at";

    private final DatabaseHelper helper;
    private final Context context;

    public PaymentRepository(Context context) {
        this.context = context.getApplicationContext();
        this.helper = DatabaseHelper.get(context);
    }

    public long submitPayment(String category, String method, long amountMinor,
                              String referenceId, String note) {
        User me = Session.requireStudent();
        if (me.getId() <= 0) {
            throw new SecurityException("Invalid session user");
        }
        String ref = PaymentMethods.isCash(method) ? "CASH-" + java.util.UUID.randomUUID()
                : Validators.normalizeReferenceForMethod(method, referenceId);
        if (!Payment.isValidCategory(category) || amountMinor != Payment.fixedAmountMinor(category)
                || ref == null || !methodExists(method)) {
            throw new IllegalArgumentException("Invalid payment");
        }
        String safeName = Validators.displayNote(me.getFullName());
        if (safeName.isEmpty()) {
            safeName = Validators.displayNote(me.getUsername());
        }
        ContentValues v = new ContentValues();
        v.put("student_id", me.getId());
        v.put("student_name", safeName);
        v.put("category", category);
        v.put("method", method);
        v.put("amount_minor", amountMinor);
        v.put("reference_id", ref);
        v.put("status", Payment.ST_PENDING);
        v.put("note", Validators.cleanNote(note));
        v.put("created_at", System.currentTimeMillis());
        return helper.getWritableDatabase().insert("payments", null, v);
    }

    public List<Payment> myPayments() {
        User me = Session.requireStudent();
        return query("student_id = ?", new String[]{String.valueOf(me.getId())});
    }

    public List<Payment> allPayments() {
        Session.requireAdmin();
        return query(null, null);
    }

    public List<Payment> paymentsForStudent(long studentId) {
        Session.requireAdmin();
        if (studentId <= 0) return new ArrayList<>();
        return query("student_id = ?", new String[]{String.valueOf(studentId)});
    }

    public String studentNameById(long studentId) {
        Session.requireAdmin();
        if (studentId <= 0) return null;
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT full_name, username FROM users WHERE id = ? AND role = ?",
                new String[]{String.valueOf(studentId), User.ROLE_STUDENT})) {
            if (c.moveToFirst()) {
                String full = c.getString(0);
                return full != null && !full.trim().isEmpty() ? full : c.getString(1);
            }
        }
        return null;
    }

    public static final class DashboardStats {
        public final int studentCount;
        public final int pendingCount;
        public final long verifiedTotalMinor;

        DashboardStats(int studentCount, int pendingCount, long verifiedTotalMinor) {
            this.studentCount = studentCount;
            this.pendingCount = pendingCount;
            this.verifiedTotalMinor = verifiedTotalMinor;
        }
    }

    public DashboardStats dashboardStats() {
        Session.requireAdmin();
        SQLiteDatabase db = helper.getReadableDatabase();
        int students = 0;
        int pending = 0;
        long verifiedMinor = 0;
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM users WHERE role = ?",
                new String[]{User.ROLE_STUDENT})) {
            if (c.moveToFirst()) students = c.getInt(0);
        }
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*), COALESCE(SUM(amount_minor), 0) FROM payments WHERE status = ?",
                new String[]{Payment.ST_VERIFIED})) {
            if (c.moveToFirst()) verifiedMinor = c.getLong(1);
        }
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM payments WHERE status = ?",
                new String[]{Payment.ST_PENDING})) {
            if (c.moveToFirst()) pending = c.getInt(0);
        }
        return new DashboardStats(students, pending, verifiedMinor);
    }

    public boolean setStatus(long paymentId, String newStatus) {
        Session.requireAdmin();
        if (paymentId <= 0) return false;
        if (!Payment.ST_VERIFIED.equals(newStatus) && !Payment.ST_REJECTED.equals(newStatus)) {
            throw new IllegalArgumentException("Bad status");
        }
        ContentValues v = new ContentValues();
        v.put("status", newStatus);
        v.put("verified_at", System.currentTimeMillis());
        String where;
        String[] args;
        if (Payment.ST_VERIFIED.equals(newStatus)) {
            where = "id = ? AND status = 'PENDING' AND method = ?";
            args = new String[]{String.valueOf(paymentId), PaymentMethods.CASH};
        } else {
            where = "id = ? AND status = 'PENDING'";
            args = new String[]{String.valueOf(paymentId)};
        }
        return helper.getWritableDatabase().update("payments", v, where, args) > 0;
    }

    public enum ScanOutcome { VERIFIED, ALREADY_VERIFIED, REJECTED, IGNORED }

    public static final class ScanEntry {
        public final String title;
        public final String detail;
        public final ScanOutcome outcome;
        public final boolean trusted;
        public final long smsDate;

        public ScanEntry(String title, String detail, ScanOutcome outcome, boolean trusted, long smsDate) {
            this.title = title;
            this.detail = detail;
            this.outcome = outcome;
            this.trusted = trusted;
            this.smsDate = smsDate;
        }
    }

    public static final class ScanResult {
        public final List<String> entries = new ArrayList<>();
        public final List<ScanEntry> items = new ArrayList<>();
        public int verified;
        public int trustedMessages;
        public int ignoredMessages;
        public int amountMismatch;
        public int conflicting;
    }

    public ScanResult scanSms() {
        Session.requireAdmin();
        synchronized (PaymentRepository.class) {
            return processMessages(SmsReader.recentInbox(context, 30));
        }
    }

    ScanResult processMessages(List<SmsReader.Raw> rawMessages) {
        ScanResult result = new ScanResult();
        List<SmsParser.ParsedSms> messages = new ArrayList<>();
        List<Long> messageDates = new ArrayList<>();
        int index = 0;

        for (SmsReader.Raw raw : rawMessages) {
            index++;
            if (!SenderPolicy.isTrusted(raw.address)) {
                result.ignoredMessages++;
                result.entries.add("SMS #" + index + " — NOT ACCEPTED: untrusted sender");
                result.items.add(new ScanEntry(
                        "Inbox SMS #" + index,
                        "Sender not on trusted allowlist",
                        ScanOutcome.IGNORED,
                        false,
                        raw.date));
                continue;
            }
            SmsParser.ParsedSms parsed = SmsParser.parse(raw.address, raw.body);
            if (parsed == null || SmsParser.paymentMethod(parsed) == null) {
                result.ignoredMessages++;
                result.entries.add("SMS #" + index + " — NOT ACCEPTED: " + raw.address
                        + " / unsupported message format or reference type");
                result.items.add(new ScanEntry(
                        raw.address + " · Inbox #" + index,
                        "Unsupported message format or invalid reference",
                        ScanOutcome.REJECTED,
                        true,
                        raw.date));
                continue;
            }
            if (!parsed.incoming) {
                result.ignoredMessages++;
                String title = parsed.sender + " · InstaPay · " + parsed.referenceId + " · "
                        + Money.format(parsed.amountMinor);
                result.entries.add(parsed.sender + " | InstaPay | " + parsed.referenceId + " | "
                        + Money.format(parsed.amountMinor)
                        + "\nNOT ACCEPTED: outgoing transfer (not a receipt)");
                result.items.add(new ScanEntry(
                        title,
                        "Outgoing transfer; incoming receipt required",
                        ScanOutcome.REJECTED,
                        true,
                        raw.date));
                continue;
            }
            messages.add(parsed);
            messageDates.add(raw.date);
        }

        result.trustedMessages = messages.size();
        Map<String, SmsParser.ParsedSms> byRef = new LinkedHashMap<>();
        Set<String> conflicted = new HashSet<>();
        for (SmsParser.ParsedSms sms : messages) {
            SmsParser.ParsedSms old = byRef.get(sms.referenceId);
            if (old == null) {
                byRef.put(sms.referenceId, sms);
            } else if (old.amountMinor != sms.amountMinor
                    || !SmsParser.paymentMethod(old).equals(SmsParser.paymentMethod(sms))) {
                conflicted.add(sms.referenceId);
            }
        }
        result.conflicting = conflicted.size();

        Set<String> processed = new HashSet<>();
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < messages.size(); i++) {
                SmsParser.ParsedSms sms = messages.get(i);
                long smsDate = messageDates.get(i);
                String method = SmsParser.paymentMethod(sms);
                String formattedAmount = Money.format(sms.amountMinor);
                String label = sms.sender + " | " + method + " | " + sms.referenceId + " | " + formattedAmount;
                String title = sms.sender + " · " + method + " · " + sms.referenceId + " · " + formattedAmount;
                String reason;
                String detail;
                ScanOutcome outcome;

                if (conflicted.contains(sms.referenceId)) {
                    reason = "NOT ACCEPTED: conflicting SMS";
                    detail = "Conflicting SMS messages share this reference";
                    outcome = ScanOutcome.REJECTED;
                } else if (!processed.add(sms.referenceId)) {
                    reason = "NOT ACCEPTED: duplicate SMS";
                    detail = "Duplicate receipt SMS in scan window";
                    outcome = ScanOutcome.IGNORED;
                } else {
                    ContentValues v = new ContentValues();
                    v.put("status", Payment.ST_VERIFIED);
                    v.put("verified_at", System.currentTimeMillis());
                    int n = db.update("payments", v,
                            "reference_id = ? AND amount_minor = ? AND status = 'PENDING' AND method = ?",
                            new String[]{sms.referenceId, String.valueOf(sms.amountMinor), method});
                    if (n > 0) {
                        result.verified += n;
                        reason = "ACCEPTED: payment verified";
                        detail = "Matched pending payment and verified";
                        outcome = ScanOutcome.VERIFIED;
                    } else {
                        reason = "NOT ACCEPTED: no matching payment";
                        detail = "No submitted payment found with this reference";
                        outcome = ScanOutcome.REJECTED;
                        try (Cursor c = db.rawQuery(
                                "SELECT method, amount_minor, status FROM payments WHERE reference_id = ?",
                                new String[]{sms.referenceId})) {
                            if (c.moveToFirst()) {
                                if (!method.equals(c.getString(0))) {
                                    reason = "NOT ACCEPTED: payment method mismatch";
                                    detail = "Payment method does not match SMS sender";
                                } else if (sms.amountMinor != c.getLong(1)) {
                                    result.amountMismatch++;
                                    reason = "NOT ACCEPTED: amount mismatch";
                                    detail = "Submitted amount does not match SMS amount";
                                } else if (Payment.ST_VERIFIED.equals(c.getString(2))) {
                                    reason = "ALREADY VERIFIED: no change";
                                    detail = "Already verified earlier";
                                    outcome = ScanOutcome.ALREADY_VERIFIED;
                                } else {
                                    reason = "NOT ACCEPTED: payment is not pending";
                                    detail = "Payment is not in pending status";
                                }
                            }
                        }
                    }
                }
                result.entries.add(label + "\n" + reason);
                result.items.add(new ScanEntry(title, detail, outcome, true, smsDate));
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return result;
    }

    public boolean addMethod(String name) {
        Session.requireAdmin();
        return false;
    }

    public List<String> methodNames() {
        Session.requireLogin();
        return java.util.Arrays.asList(PaymentMethods.INSTAPAY, PaymentMethods.VODAFONE, PaymentMethods.CASH);
    }

    private boolean methodExists(String name) {
        return PaymentMethods.isValid(name);
    }

    private List<Payment> query(String where, String[] args) {
        List<Payment> out = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM payments" + (where == null ? "" : " WHERE " + where)
                + " ORDER BY created_at DESC";
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) {
                out.add(new Payment(c.getLong(0), c.isNull(1) ? -1 : c.getLong(1), c.getString(2),
                        c.getString(3), c.getString(4), c.getLong(5), c.getString(6),
                        c.getString(7), c.getString(8), c.getLong(9), c.isNull(10) ? 0 : c.getLong(10)));
            }
        }
        return out;
    }
}
