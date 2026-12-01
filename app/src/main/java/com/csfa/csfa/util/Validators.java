package com.csfa.csfa.util;

import com.csfa.csfa.model.PaymentMethods;

import java.util.Locale;
import java.util.regex.Pattern;

public final class Validators {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.]{4,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+\\-]{1,64}@[A-Za-z0-9.\\-]{1,200}\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^01[0125]\\d{8}$");
    private static final Pattern PERSON_NAME = Pattern.compile("^(?=.*\\p{L})[\\p{L} .'\\-]{2,60}$");
    private static final Pattern METHOD_NAME = Pattern.compile("^[\\p{L}0-9 ._\\-]{2,30}$");

    private Validators() {}

    public static String username(String s) {
        if (s == null || !USERNAME.matcher(s).matches()) {
            return "4-20 characters: letters, digits, dot or underscore";
        }
        return null;
    }

    public static String password(String s) {
        if (s == null || s.length() < 8 || s.length() > 64) return "Password must be 8-64 characters";
        boolean letter = false, digit = false;
        for (int i = 0; i < s.length();) {
            int cp = s.codePointAt(i);
            int type = Character.getType(cp);
            if (Character.isISOControl(cp) || type == Character.SURROGATE || type == Character.UNASSIGNED) {
                return "Password contains unsupported characters";
            }
            if (Character.isLetter(cp)) letter = true;
            if (Character.isDigit(cp)) digit = true;
            i += Character.charCount(cp);
        }
        if (!letter || !digit) return "Password must contain letters and digits";
        return null;
    }

    public static String personName(String s) {
        if (s == null || !PERSON_NAME.matcher(s.trim()).matches()) return "Enter a valid name (2-60 letters)";
        return null;
    }

    public static String email(String s) {
        if (s == null || !EMAIL.matcher(s.trim()).matches()) return "Enter a valid email address";
        return null;
    }

    public static String phone(String s) {
        if (normalizePhone(s) == null) return "Enter a valid Egyptian mobile number (e.g. 01012345678)";
        return null;
    }

    public static String methodName(String s) {
        if (s == null || !METHOD_NAME.matcher(s.trim()).matches()) return "2-30 characters (letters, digits, space)";
        return null;
    }

    private static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9]{6,20}$");
    private static final Pattern INSTAPAY_REF = Pattern.compile("^(?=.*[A-Za-z])[A-Za-z0-9]{6,20}$");
    private static final Pattern VODAFONE_TRX = Pattern.compile("^[0-9]{6,20}$");
    private static final Pattern REFERENCE_CHAR = Pattern.compile("^[A-Za-z0-9]*$");
    private static final Pattern VODAFONE_TRX_CHAR = Pattern.compile("^[0-9]*$");

    public static String reference(String s) {
        if (normalizeReference(s) == null) return "Enter the Ref# from your InstaPay receipt (6-20 letters/digits)";
        return null;
    }

    public static String normalizeReference(String s) {
        if (s == null) return null;
        String t = s.trim();
        return REFERENCE.matcher(t).matches() ? t.toUpperCase(Locale.ROOT) : null;
    }

    public static String normalizeReferenceForMethod(String method, String s) {
        if (PaymentMethods.isCash(method) || s == null) return null;
        String t = s.trim();
        if (PaymentMethods.VODAFONE.equals(method)) {
            return VODAFONE_TRX.matcher(t).matches() ? t : null;
        }
        if (PaymentMethods.INSTAPAY.equals(method)) {
            return INSTAPAY_REF.matcher(t).matches() ? t.toUpperCase(Locale.ROOT) : null;
        }
        return null;
    }

    public static String referenceError(String method, String s) {
        if (PaymentMethods.isCash(method)) return null;
        if (normalizeReferenceForMethod(method, s) != null) return null;
        if (PaymentMethods.VODAFONE.equals(method)) {
            return "Enter a valid TRX ID (6-20 digits)";
        }
        return "Enter a valid Ref# / RefID (6-20 letters/digits, include at least one letter)";
    }

    public static String referencePartialError(String method, String s) {
        if (PaymentMethods.isCash(method) || s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        if (PaymentMethods.VODAFONE.equals(method)) {
            if (!VODAFONE_TRX_CHAR.matcher(t).matches() || t.length() > 20) {
                return "TRX ID must contain digits only (6-20 digits)";
            }
            return null;
        }
        if (!REFERENCE_CHAR.matcher(t).matches() || t.length() > 20) {
            return "Ref# / RefID must contain letters and digits only (6-20 characters)";
        }
        return null;
    }

    public static final int MAX_COMMENT_LENGTH = 300;

    public static String commentError(String value) {
        if (value == null) return null;
        if (value.length() > MAX_COMMENT_LENGTH) return "Comment must be 300 characters or fewer";
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            int type = Character.getType(cp);
            if (type == Character.CONTROL || type == Character.FORMAT
                    || type == Character.SURROGATE || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR || type == Character.UNASSIGNED)
                return "Comment contains unsupported characters";
            i += Character.charCount(cp);
        }
        return null;
    }

    public static String cleanNote(String s) {
        if (commentError(s) != null) throw new IllegalArgumentException("Invalid comment");
        return s == null ? "" : s.trim();
    }

    public static String displayNote(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length() && out.length() < MAX_COMMENT_LENGTH;) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (out.length() + Character.charCount(cp) > MAX_COMMENT_LENGTH) break;
            String part = new String(Character.toChars(cp));
            out.append(commentError(part) == null ? part : " ");
        }
        return out.toString().trim();
    }

    public static String normalizePhone(String raw) {
        if (raw == null) return null;
        String p = raw.replaceAll("[\\s\\-()]", "");
        if (p.startsWith("+20")) p = "0" + p.substring(3);
        else if (p.startsWith("0020")) p = "0" + p.substring(4);
        else if (p.startsWith("20") && p.length() == 12) p = "0" + p.substring(2);
        return PHONE.matcher(p).matches() ? p : null;
    }
}
