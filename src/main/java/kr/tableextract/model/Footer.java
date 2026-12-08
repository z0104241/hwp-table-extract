package kr.tableextract.model;

/** HWP 꼬리말: 로고 + 문서코드(좌) + 용지표기(우). 모든 시트 맨 아래에 행으로 삽입된다. */
public class Footer {
    public final String left, right;
    public final Img logo;   // null 가능

    public Footer(String left, String right, Img logo) {
        this.left = left == null ? "" : left;
        this.right = right == null ? "" : right;
        this.logo = logo;
    }

    public boolean isEmpty() { return left.isBlank() && right.isBlank() && logo == null; }
}
