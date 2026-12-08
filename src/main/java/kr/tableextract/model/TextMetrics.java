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

    /** 셀 전체. 글자 서식 구간(run)은 줄이 아니라 글자 단위이므로, 문단(줄바꿈)마다 구간별 글자 폭을 합산한다. */
    public static long estimateHeight(Cell c, double defaultPt, long availHu) {
        double pt = c.fontPt > 0 ? c.fontPt : defaultPt;
        if (c.runs == null || c.runs.isEmpty()) return estimateHeight(c.text, pt, c.bold, availHu);
        long avail = Math.max(availHu, 600);
        double sum = 3;
        String text = c.text;
        int pos = 0;
        for (String para : text.split("\n", -1)) {
            int s = pos, e = pos + para.length();
            double w = 0, maxPt = 0;
            for (int i = s; i < e; i++) {
                double rp = pt; boolean rb = c.bold;
                for (Cell.Run r : c.runs) if (i >= r.start && i < r.end) { if (r.pt > 0) rp = r.pt; rb = r.bold; break; }
                char ch = text.charAt(i);
                w += (ch < 0x80 ? (ch == ' ' ? 0.32 : 0.56) : 1.0) * rp * 100 * (rb ? 1.06 : 1.0) * 1.06;
                maxPt = Math.max(maxPt, rp);
            }
            if (maxPt == 0) maxPt = pt;
            sum += Math.max(1, Math.ceil(w / avail)) * maxPt * 1.42;
            pos = e + 1;
        }
        return Math.round(sum * 100);
    }
}
