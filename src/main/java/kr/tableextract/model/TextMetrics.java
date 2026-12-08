package kr.tableextract.model;

/** 글 내용이 차지할 높이 추정(Excel/HWP 공용). */
public final class TextMetrics {
    private TextMetrics() { }

    /** 줄 수(너비 availHu 안에서 줄바꿈 가정). */
    static double lines(String text, double pt, boolean bold, long availHu) {
        double lines = 0;
        long avail = Math.max(availHu, 600);
        for (String ln : text.split("\n", -1)) {
            double w = 0;
            for (char ch : ln.toCharArray()) w += (ch < 0x80 ? (ch == ' ' ? 0.32 : 0.56) : 1.0);
            w *= pt * 100 * (bold ? 1.06 : 1.0) * 1.06;
            lines += Math.max(1, Math.ceil(w / avail));
        }
        return lines;
    }

    /** 필요한 높이(HWPUNIT, 1pt=100): 줄 수 × 글자 크기 × 1.42 + 3pt. */
    public static long estimateHeight(String text, double pt, boolean bold, long availHu) {
        return Math.round((lines(text, pt, bold, availHu) * pt * 1.42 + 3) * 100);
    }

    /** 셀 전체(문단별 서식이 있으면 문단별로 합산). */
    public static long estimateHeight(Cell c, double defaultPt, long availHu) {
        double pt = c.fontPt > 0 ? c.fontPt : defaultPt;
        if (c.runs == null || c.runs.isEmpty()) return estimateHeight(c.text, pt, c.bold, availHu);
        double sum = 3;
        for (Cell.Run r : c.runs) {
            String seg = c.text.substring(Math.min(r.start, c.text.length()), Math.min(r.end, c.text.length()));
            double rp = r.pt > 0 ? r.pt : pt;
            sum += lines(seg, rp, r.bold, availHu) * rp * 1.42;
        }
        return Math.round(sum * 100);
    }
}
