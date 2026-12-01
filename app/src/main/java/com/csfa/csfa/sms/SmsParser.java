package com.csfa.csfa.sms;

import com.csfa.csfa.util.Money;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SmsParser {
    public static final class ParsedSms {
        public final long amountMinor;
        public final String referenceId, sender, referenceLabel;
        public final boolean incoming;

        private ParsedSms(long amount, String ref, String sender, String label, boolean incoming) {
            this.amountMinor = amount;
            this.referenceId = ref.toUpperCase(Locale.ROOT);
            this.sender = sender;
            this.referenceLabel = label;
            this.incoming = incoming;
        }
    }

    private static final String AMOUNT =
            "((?:[0-9]{1,7}|[0-9]{1,3}(?:,[0-9]{3}){1,2})(?:\\.[0-9]{1,20})?)";

    private static final Pattern QNB = Pattern.compile(
            "IPN transfer (received|sent) with amount of EGP " + AMOUNT
                    + " (on|from) (?:\\*{1,6}|[Xx]{1,6})?[0-9]{1,10}"
                    + " on [0-9]{1,2}/[0-9]{1,2}(?:/[0-9]{2,4})?"
                    + " at [0-9]{1,2}:[0-9]{2}(?: (?:AM|PM))?\\."
                    + " (Ref#|RefID:) ?([A-Za-z0-9]{6,20})\\."
                    + " For more details call (?:16607|16990)\\.?");

    private static final String VF_NAME_CHAR =
            "A-Za-z0-9._\\-\\u0621-\\u064A\\u066E-\\u06D3\\u064B-\\u065F\\u0670";

    private static final String QNB_AR_NAME_CHAR = VF_NAME_CHAR + "@";

    private static final Pattern QNB_AR = Pattern.compile(
            "تم (إستقبال|استقبال|إرسال|ارسال) تحويل لحظي (إلى|الى|من) حسابكم"
                    + " (?:\\*{1,6}|[Xx]{1,6})?[0-9]{1,10}"
                    + " بمبلغ " + AMOUNT + " (?:جم|ج\\.م\\.?)"
                    + " (من|إلى|الى) "
                    + "[" + QNB_AR_NAME_CHAR + "]{1,40}(?: [" + QNB_AR_NAME_CHAR + "]{1,40}){0,24}"
                    + " (?:في|فى) [0-9]{1,2}:[0-9]{2}(?: (?:AM|PM|ص|م))?"
                    + " يوم [0-9]{1,2}[-/][0-9]{1,2}(?:[-/][0-9]{2,4})?"
                    + " رقم المعاملة:? ?([A-Za-z0-9]{6,20})\\.?"
                    + " للمزيد (?:أتصل|اتصل) (?:ب |بـ ?|على )?(?:16990|16607)\\.?");

    private static final Pattern VF = Pattern.compile(
            "تم استلام مبلغ " + AMOUNT + " جنيه من (?:\\+?20)?[0-9]{10,11}[؛;]"
                    + " المسجل (?:بإسم|باسم) "
                    + "[" + VF_NAME_CHAR + "]{1,40}(?: [" + VF_NAME_CHAR + "]{1,40}){0,24}"
                    + " على رقم محفظتك (?:\\+?20)?[0-9]{10,11}"
                    + " بتاريخ [0-9]{1,2}:[0-9]{2} [0-9]{1,2}[-/][0-9]{1,2}[-/][0-9]{2,4}\\.?"
                    + " رصيدك الحالي: (?:[0-9]{1,10}|[0-9]{1,3}(?:,[0-9]{3}){1,3})(?:\\.[0-9]{1,20})? جنيه"
                    + " رقم العملية: ?([0-9]{6,20})"
                    + " تقدر تتابع كل مصروفاتك من تاريخ المعاملات على أبلكيشن أنا فودافون https?://vf\\.eg/vfcash\\.?");

    private SmsParser() {}

    public static String paymentMethod(ParsedSms sms) {
        if (sms == null) return null;
        return SenderPolicy.QNB_EGYPT.equals(sms.sender) ? "InstaPay" : "Vodafone Cash";
    }

    static String clean(String body) {
        if (body == null || body.length() > 1024) return null;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') continue;
            int type = Character.getType(c);
            if (Character.isISOControl(c) || type == Character.FORMAT || type == Character.SURROGATE
                    || Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                return null;
            }
        }
        return body.replaceAll("[ \\t\\r\\n]+", " ").trim();
    }

    static long parseAmountMinor(String raw) {
        if (raw == null) return -1;
        String normalized = raw.replace(",", "");
        int dot = normalized.indexOf('.');
        if (dot >= 0) {
            String frac = normalized.substring(dot + 1);
            for (int i = 2; i < frac.length(); i++) {
                if (frac.charAt(i) != '0') return -1;
            }
            if (frac.length() > 2) {
                normalized = normalized.substring(0, dot + 3);
            }
        }
        return Money.parseToMinor(normalized);
    }

    public static ParsedSms parse(String sender, String body) {
        if (!SenderPolicy.isTrusted(sender)) return null;
        String text = clean(body);
        if (text == null) return null;
        if (SenderPolicy.QNB_EGYPT.equals(sender)) {
            Matcher m = QNB.matcher(text);
            if (m.matches()) {
                boolean incoming = "received".equals(m.group(1));
                if (!(incoming ? "on" : "from").equals(m.group(3))) return null;
                long amount = parseAmountMinor(m.group(2));
                return amount > 0 ? new ParsedSms(amount, m.group(5), sender, m.group(4), incoming) : null;
            }
            Matcher ar = QNB_AR.matcher(text);
            if (!ar.matches()) return null;
            String action = ar.group(1);
            boolean incoming = "إستقبال".equals(action) || "استقبال".equals(action);
            String accountPrep = ar.group(2);
            String partyPrep = ar.group(4);
            if (incoming) {
                if ((!"إلى".equals(accountPrep) && !"الى".equals(accountPrep))
                        || !"من".equals(partyPrep)) {
                    return null;
                }
            } else {
                if (!"من".equals(accountPrep)
                        || (!"إلى".equals(partyPrep) && !"الى".equals(partyPrep))) {
                    return null;
                }
            }
            long amount = parseAmountMinor(ar.group(3));
            return amount > 0 ? new ParsedSms(amount, ar.group(5), sender, "RefID:", incoming) : null;
        }
        Matcher m = VF.matcher(text);
        if (!m.matches()) return null;
        long amount = parseAmountMinor(m.group(1));
        return amount > 0 ? new ParsedSms(amount, m.group(2), sender, "TRX ID:", true) : null;
    }
}
