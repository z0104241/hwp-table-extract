package kr.tableextract.model;

/** 셀 한 변의 테두리. null 이면 선 없음. */
public final class Border {
    public enum Style { SOLID, DASH, DOT, DASH_DOT, DASH_DOT_DOT, LONG_DASH, DOUBLE }

    public final Style style;
    public final double mm;
    public final int rgb;

    public Border(Style style, double mm, int rgb) {
        this.style = style; this.mm = mm; this.rgb = rgb;
    }

    /** 같은 변을 두 셀이 서로 다르게 정의했을 때 더 두드러진 쪽을 고르는 기준. */
    public double strength() {
        return mm + (style == Style.DOUBLE ? 1 : 0);
    }

    public static Border stronger(Border a, Border b) {
        if (a == null) return b;
        if (b == null) return a;
        return b.strength() > a.strength() ? b : a;
    }

    @Override public boolean equals(Object o) {
        return o instanceof Border b && b.style == style && Math.abs(b.mm - mm) < 1e-6 && b.rgb == rgb;
    }

    @Override public int hashCode() { return java.util.Objects.hash(style, Math.round(mm * 100), rgb); }

    @Override public String toString() { return style + "/" + mm + "/" + Integer.toHexString(rgb); }
}
