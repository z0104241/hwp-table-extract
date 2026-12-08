package kr.tableextract.model;

import java.util.ArrayList;
import java.util.List;

/** 표의 셀. row/col 은 0 기반, 병합 시 좌상단 셀만 존재한다. */
public class Cell {
    public enum HAlign { LEFT, CENTER, RIGHT, DISTRIBUTED }
    public enum VAlign { TOP, CENTER, BOTTOM }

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
    public final List<Img> images = new ArrayList<>();
    /** 그리지 않을 테두리(비트): 셀 안에 펼친 문단 행 등에서 사용. */
    public static final int NO_TOP = 1, NO_BOTTOM = 2, NO_LEFT = 4, NO_RIGHT = 8;
    public int noBorder;

    /** 문단별 글자 서식(서로 다를 때만 채움). start/end 는 text 안의 위치. */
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

    /** 위치/병합만 바꾼 복사본 (서식·그림 유지). */
    public Cell moved(int newRow, int newCol, int newRowSpan, int newColSpan) {
        Cell c = new Cell(newRow, newCol, newRowSpan, newColSpan, text, widthHu, heightHu, bgRgb);
        c.fontPt = fontPt; c.bold = bold; c.fontRgb = fontRgb; c.hAlign = hAlign; c.vAlign = vAlign;
        c.images.addAll(images);
        c.noBorder = noBorder;
        c.runs = runs;
        return c;
    }
}
