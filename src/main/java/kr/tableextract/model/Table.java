package kr.tableextract.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/** 추출된 표 1개 (= 시트 1개). 같은 페이지의 표를 세로로 쌓은 합성 표일 수 있다. */
public class Table {
    /** 페이지 그룹 순번(1부터). 중첩 표는 부모 그룹의 순번을 따른다. */
    public final int index;
    /** 중첩 표 순번(1부터), 그룹 본표는 0. */
    public final int nestedIndex;
    /** 시트명 후보(앞 문단 / 첫 셀 텍스트). 없으면 빈 문자열. */
    public final String title;
    public final int rows, cols;
    public final List<Cell> cells = new ArrayList<>();
    /** 합성 표의 열 너비(HWPUNIT). null 이면 셀에서 계산. */
    public long[] colWidthOverride;
    /** 행 높이(HWPUNIT) 직접 지정(문단/중첩표를 펼친 표). null 이면 셀에서 계산. */
    public long[] rowHeightOverride;
    /** 이 표(합성이면 구성 표들)가 차지하는 높이 추정치(HWPUNIT). */
    public long heightHu;
    /** 꼬리말(모든 시트에 동일하게 부여). */
    public Footer footer;
    /** 원본 HWP 에서 한 쪽에 들어가던 묶음이면 true → 인쇄 시 한 쪽 높이에 맞춘다. */
    public boolean fitOnePage;
    /** 본문 문단 1줄짜리 표: 쌓을 때 열 격자에 영향 없이 가로 전체를 차지한다. */
    public boolean fullWidth;

    public Table(int index, int nestedIndex, String title, int rows, int cols) {
        this.index = index; this.nestedIndex = nestedIndex;
        this.title = title == null ? "" : title;
        this.rows = rows; this.cols = cols;
    }

    public Table withIndex(int newIndex, int newNested) {
        Table t = new Table(newIndex, newNested, title, rows, cols);
        t.cells.addAll(cells);
        t.colWidthOverride = colWidthOverride;
        t.rowHeightOverride = rowHeightOverride;
        t.footer = footer;
        t.fitOnePage = fitOnePage;
        t.fullWidth = fullWidth;
        t.heightHu = heightHu;
        return t;
    }

    /** 격자 열 너비(HWPUNIT). 단일 열 셀로 먼저 확정하고, 병합 셀로 남는 열을 채운다. */
    public long[] colWidths() {
        if (colWidthOverride != null) return colWidthOverride;
        long[] w = new long[cols];
        for (Cell c : cells) if (c.colSpan == 1 && c.col < cols) w[c.col] = Math.max(w[c.col], c.widthHu);
        for (int span = 2; span <= cols; span++) {
            for (Cell c : cells) {
                if (c.colSpan != span || c.col + span > cols) continue;
                long known = 0; int zero = 0;
                for (int i = c.col; i < c.col + span; i++) { known += w[i]; if (w[i] == 0) zero++; }
                if (zero > 0 && c.widthHu > known) {
                    long each = (c.widthHu - known) / zero;
                    for (int i = c.col; i < c.col + span; i++) if (w[i] == 0) w[i] = each;
                }
            }
        }
        for (int i = 0; i < cols; i++) if (w[i] == 0) w[i] = 4000;
        return w;
    }

    /** 행 높이(HWPUNIT). 단일 행 셀 기준, 없으면 병합 셀 높이를 균등 분배. */
    public long[] rowHeights() {
        if (rowHeightOverride != null) return rowHeightOverride;
        long[] h = new long[rows];
        for (Cell c : cells) if (c.rowSpan == 1 && c.row < rows) h[c.row] = Math.max(h[c.row], c.heightHu);
        for (Cell c : cells) {
            if (c.rowSpan <= 1 || c.row >= rows) continue;
            long known = 0; int zero = 0;
            for (int r = c.row; r < Math.min(rows, c.row + c.rowSpan); r++) { known += h[r]; if (h[r] == 0) zero++; }
            if (zero > 0 && c.heightHu > known) {
                long each = (c.heightHu - known) / zero;
                for (int r = c.row; r < Math.min(rows, c.row + c.rowSpan); r++) if (h[r] == 0) h[r] = each;
            }
        }
        return h;
    }

    public long totalHeight() {
        long s = 0;
        for (long v : rowHeights()) s += v;
        return s;
    }

    /**
     * 여러 표를 세로로 쌓아 하나의 표로 만든다. 열 경계(누적 폭)의 합집합으로 공통 격자를 만들고
     * 각 셀의 colSpan 을 재계산한다.
     */
    public static Table stack(int index, String title, List<Table> parts) {
        if (parts.size() == 1) return parts.get(0).withIndex(index, 0);
        final long TOL = 500;
        List<long[]> bounds = new ArrayList<>();
        TreeSet<Long> all = new TreeSet<>();
        boolean anyGrid = false;
        for (Table t : parts) if (!t.fullWidth) anyGrid = true;
        for (Table t : parts) {
            if (t.fullWidth && anyGrid) { bounds.add(null); continue; }      // 본문 문단은 격자에 영향 없음
            long[] w = t.colWidths();
            long[] b = new long[w.length + 1];
            for (int i = 0; i < w.length; i++) b[i + 1] = b[i] + w[i];
            bounds.add(b);
            for (long v : b) all.add(v);
        }
        List<Long> grid = new ArrayList<>();
        for (long v : all) if (grid.isEmpty() || v - grid.get(grid.size() - 1) > TOL) grid.add(v);
        int cols = grid.size() - 1;
        int rows = 0;
        for (Table t : parts) rows += t.rows;
        Table out = new Table(index, 0, title, rows, cols);
        long[] cw = new long[cols];
        for (int i = 0; i < cols; i++) cw[i] = grid.get(i + 1) - grid.get(i);
        out.colWidthOverride = cw;
        long[] rhAll = new long[rows];
        out.rowHeightOverride = rhAll;
        int rowOffset = 0;
        for (int p = 0; p < parts.size(); p++) {
            Table t = parts.get(p);
            long[] b = bounds.get(p);
            for (Cell c : t.cells) {
                if (b == null) { out.cells.add(c.moved(c.row + rowOffset, 0, c.rowSpan, cols)); continue; }
                int s = nearest(grid, b[Math.min(c.col, b.length - 1)]);
                int e = nearest(grid, b[Math.min(c.col + c.colSpan, b.length - 1)]);
                if (e <= s) e = Math.min(cols, s + 1);
                out.cells.add(c.moved(c.row + rowOffset, s, c.rowSpan, e - s));
            }
            System.arraycopy(t.rowHeights(), 0, rhAll, rowOffset, t.rows);
            rowOffset += t.rows;
            out.heightHu += t.heightHu;
        }
        return out;
    }

    private static int nearest(List<Long> grid, long v) {
        int best = 0; long bd = Long.MAX_VALUE;
        for (int i = 0; i < grid.size(); i++) {
            long d = Math.abs(grid.get(i) - v);
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    @Override public String toString() { return "Table#" + index + "." + nestedIndex + " " + rows + "x" + cols + " " + Arrays.toString(new long[]{heightHu}); }
}
