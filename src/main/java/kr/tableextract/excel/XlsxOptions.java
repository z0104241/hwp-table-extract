package kr.tableextract.excel;

/** 변환 옵션(설정 화면에서 바뀜). 기본값 = 현재 동작. */
public class XlsxOptions {
    /** 시트 이름 규칙. */
    public enum SheetNaming {
        /** 표 앞 문단 → 첫 셀 글자 → 표N (기본) */
        AUTO,
        /** 항상 표N / 쪽N */
        NUMBERED
    }

    /** 같은 쪽에 세로로 이어진 표를 한 시트로 합친다. false 면 표마다 시트. */
    public boolean mergePageTables = true;
    /** 시트 이름 앞에 쪽(표) 번호를 붙인다. */
    public boolean prefixNumber = true;
    public SheetNaming sheetNaming = SheetNaming.AUTO;
    /** 꼬리말(로고/문서코드/규격)을 모든 시트 아래에 넣는다. */
    public boolean includeFooter = true;
    /** 내용 밖(아래 행·오른쪽 열) 숨기기 + 페이지 나누기 미리보기. */
    public boolean hideOutside = true;
    /** 표 안 그림(로고·사진)을 넣는다. */
    public boolean includePictures = true;
    /** 글자 크기/굵기/색/배경색 등 HWP 서식을 재현한다. false 면 기본 서식. */
    public boolean keepFormatting = true;
    /** 표 밖의 본문 문단(제목·안내문)을 시트에 넣는다. */
    public boolean includeBodyText = true;

    public XlsxOptions copy() {
        XlsxOptions o = new XlsxOptions();
        o.mergePageTables = mergePageTables; o.prefixNumber = prefixNumber; o.sheetNaming = sheetNaming;
        o.includeFooter = includeFooter; o.hideOutside = hideOutside; o.includePictures = includePictures;
        o.keepFormatting = keepFormatting; o.includeBodyText = includeBodyText;
        return o;
    }
}
