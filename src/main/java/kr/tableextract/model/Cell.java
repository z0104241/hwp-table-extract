package kr.tableextract.model;

import java.util.ArrayList;
import java.util.List;

/** 표의 셀. row/col 은 0 기반, 병합 시 좌상단 셀만 존재한다. */
public class Cell {
    public enum HAlign { LEFT, CENTER, RIGHT, DISTRIBUTED }
    public enum VAlign { TOP, CENTER, BOTTOM }

    /** 변 비트: clearSides 에 사용. */
    public static final int TOP = 1, BOTTOM = 2, LEFT = 4, RIGHT = 8, ALL_SIDES = 15;

    public final int row, col, rowSpan, colSpan;
    public final String text;
    public final long widthHu, heightHu;   // HWPUNIT (1/7200 inch)
    public final Integer bgRgb;            // 0xRRGGBB, 없으면 null

    // 글자/문단 서식 (HWP 에서 읽음). 미지정이면 0/null.
    public double fontPt;                  // 0 이면 기본(10pt)
    public boolean bold;
    public Integer fontRgb;                // 검정이 아닐 때만
    public HAlign hAlign;                  // null 이면 휴리스틱
    public VAlign vAlign;                  // null 이면 가운데
    /** 왼쪽 들여쓰기(HWPUNIT). 0 이면 없음. */
    public long indentHu;
    public final List<Img> images = new ArrayList<>();

    /** 네 변 테두리(null = 선 없음). */
    public Border top, bottom, left, right;

    /** 글자 단위 서식(서로 다를 때만 채움). start/end 는 text 안의 위치. */
    public static final class Run {
        public final int start, end;
        public final double pt;
        public final boolean bold;
        public final Integer rgb;
        public Run(int start, int end, double pt, boolean bold, Integer rgb) { this.start = start; this.end = end; this.pt = pt; this.bold = bold; this.rgb = rgb; }
    }
    public List<Run> runs;

    public Cell(int row, int col, int rowSpan, int colSpan, String text, long widthHu, long heightHu, Integer bgRgb) {
        this.row = row; this.col = col;
        this.rowSpan = Math.max(1, rowSpan); this.colSpan = Math.max(1, colSpan);
        this.text = text == null ? "" : text;
        this.widthHu = widthHu; this.heightHu = heightHu; this.bgRgb = bgRgb;
    }

    /** 글자·문단 서식, 그림, 테두리를 다른 셀에서 복사한다. */
    public Cell copyFormatFrom(Cell o) {
        fontPt = o.fontPt; bold = o.bold; fontRgb = o.fontRgb; hAlign = o.hAlign; vAlign = o.vAlign; indentHu = o.indentHu;
        images.addAll(o.images);
        top = o.top; bottom = o.bottom; left = o.left; right = o.right;
        runs = o.runs;
        return this;
    }

    /** 위치/병합만 바꾼 복사본 (서식·그림·테두리 유지). */
    public Cell moved(int newRow, int newCol, int newRowSpan, int newColSpan) {
        Cell c = new Cell(newRow, newCol, newRowSpan, newColSpan, text, widthHu, heightHu, bgRgb);
        c.fontPt = fontPt; c.bold = bold; c.fontRgb = fontRgb; c.hAlign = hAlign; c.vAlign = vAlign; c.indentHu = indentHu;
        c.images.addAll(images);
        c.top = top; c.bottom = bottom; c.left = left; c.right = right;
        c.runs = runs;
        return c;
    }

    /** 지정한 변(TOP|BOTTOM|LEFT|RIGHT 조합)의 테두리를 없앤 복사본. */
    public Cell withoutSides(int mask) {
        Cell c = moved(row, col, rowSpan, colSpan);
        if ((mask & TOP) != 0) c.top = null;
        if ((mask & BOTTOM) != 0) c.bottom = null;
        if ((mask & LEFT) != 0) c.left = null;
        if ((mask & RIGHT) != 0) c.right = null;
        return c;
    }
}
