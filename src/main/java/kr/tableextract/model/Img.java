package kr.tableextract.model;

/** 문서에 포함된 그림. data 는 PNG/JPEG/BMP/GIF 원본 바이트. */
public class Img {
    public final byte[] data;
    public final String ext;
    /** HWP 상 표시 크기 (HWPUNIT) */
    public final long widthHu, heightHu;

    public Img(byte[] data, String ext, long widthHu, long heightHu) {
        this.data = data; this.ext = ext == null ? "" : ext.toLowerCase();
        this.widthHu = widthHu; this.heightHu = heightHu;
    }
}
