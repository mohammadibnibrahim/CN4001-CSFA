package com.csfa.csfa.util;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Money {

    private static final Pattern AMOUNT = Pattern.compile("^\\d{1,7}([.,]\\d{1,2})?$");

    private Money() {}

    public static long parseToMinor(String text) {
        if (text == null) return -1;
        String t = text.trim();
        if (!AMOUNT.matcher(t).matches()) return -1;
        t = t.replace(',', '.');
        long minor = new BigDecimal(t).movePointRight(2).longValue();
        return minor > 0 ? minor : -1;
    }

    public static String format(long minor) {
        long absMinor = minor < 0 ? Math.abs(minor) : minor;
        String sign = minor < 0 ? "-" : "";
        return String.format(Locale.US, "%s%d.%02d EGP", sign, absMinor / 100, absMinor % 100);
    }

    public static String formatPretty(long minor) {
        long absMinor = minor < 0 ? Math.abs(minor) : minor;
        String sign = minor < 0 ? "-" : "";
        return String.format(Locale.US, "%s%,d.%02d EGP", sign, absMinor / 100, absMinor % 100);
    }
}
