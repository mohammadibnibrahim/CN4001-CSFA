package com.csfa.csfa.sms;

import android.content.Context;
import android.database.Cursor;
import android.provider.Telephony;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SmsReader {

    public static final class Raw {
        public final long id;
        public final String address;
        public final String body;
        public final long date;

        Raw(String address, String body) {
            this(-1L, address, body, 0L);
        }

        Raw(long id, String address, String body, long date) {
            this.id = id;
            this.address = address;
            this.body = body;
            this.date = date;
        }
    }

    private static final int MAX_MESSAGES = 500;
    private static final String[] PROJECTION_WITH_BODY = {
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
    };
    private static final String[] PROJECTION_METADATA_ONLY = {
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.DATE
    };

    private SmsReader() {}

    public static List<Raw> recentInbox(Context context, int days) {
        List<Raw> out = new ArrayList<>();
        int windowDays = Math.max(1, days);
        long since = System.currentTimeMillis() - windowDays * 86_400_000L;
        Set<Long> seenIds = new HashSet<>();

        String trustedWhere = Telephony.Sms.ADDRESS + " IN (?, ?, ?, ?) AND " + Telephony.Sms.DATE + " >= ?";
        String[] trustedArgs = {
                SenderPolicy.QNB_EGYPT,
                SenderPolicy.VF_CASH,
                SenderPolicy.VFCASH,
                SenderPolicy.VF_CASH_SPACE,
                String.valueOf(since)
        };
        collectQuery(context, trustedWhere, trustedArgs, out, seenIds, true);

        if (out.size() < MAX_MESSAGES) {
            String recentWhere = Telephony.Sms.DATE + " >= ?";
            String[] recentArgs = {String.valueOf(since)};
            collectQuery(context, recentWhere, recentArgs, out, seenIds, false);
        }

        Collections.sort(out, (a, b) -> Long.compare(b.date, a.date));
        return out;
    }

    private static void collectQuery(Context context, String selection, String[] args,
                                     List<Raw> out, Set<Long> seenIds, boolean readBody) {
        String[] projection = readBody ? PROJECTION_WITH_BODY : PROJECTION_METADATA_ONLY;
        try (Cursor c = context.getContentResolver().query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                selection,
                args,
                Telephony.Sms.DATE + " DESC")) {
            if (c == null) return;
            while (c.moveToNext() && out.size() < MAX_MESSAGES) {
                long id = c.getLong(0);
                if (id >= 0 && !seenIds.add(id)) continue;
                String address = c.getString(1);
                if (readBody) {
                    String body = SenderPolicy.isTrusted(address) ? c.getString(2) : null;
                    out.add(new Raw(id, address, body, c.getLong(3)));
                } else {
                    out.add(new Raw(id, address, null, c.getLong(2)));
                }
            }
        }
    }
}
