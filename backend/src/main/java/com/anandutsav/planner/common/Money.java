package com.anandutsav.planner.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private Money() {}

    public static BigDecimal of(double v) { return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP); }
    public static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
    public static BigDecimal round(BigDecimal v) { return nz(v).setScale(2, RoundingMode.HALF_UP); }

    public static BigDecimal pct(BigDecimal base, double percent) {
        return round(nz(base).multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
    }

    public static BigDecimal div(BigDecimal a, long b) {
        return b <= 0 ? BigDecimal.ZERO.setScale(2) : nz(a).divide(BigDecimal.valueOf(b), 2, RoundingMode.HALF_UP);
    }

    /** Indian digit grouping without a currency sign, e.g. 1,25,000. */
    public static String fmt(BigDecimal v) {
        BigDecimal r = nz(v).setScale(0, RoundingMode.HALF_UP);
        String s = r.abs().toPlainString();
        if (s.length() > 3) {
            String last3 = s.substring(s.length() - 3);
            String rest = s.substring(0, s.length() - 3).replaceAll("\\B(?=(\\d{2})+(?!\\d))", ",");
            s = rest + "," + last3;
        }
        return (r.signum() < 0 ? "-" : "") + s;
    }
}
