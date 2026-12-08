package kr.tableextract.tools;

import org.apache.poi.poifs.filesystem.DocumentInputStream;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;

import java.io.File;
import java.nio.file.Files;

/** HWP 안의 PrvImage(첫 쪽 미리보기)를 꺼내 저장한다(개발용). 사용: PrvImage <outDir> <hwp...> */
public class PrvImage {
    public static void main(String[] a) throws Exception {
        File outDir = new File(a[0]);
        outDir.mkdirs();
        for (int i = 1; i < a.length; i++) {
            File f = new File(a[i]);
            try (POIFSFileSystem fs = new POIFSFileSystem(f, true)) {
                if (!fs.getRoot().hasEntry("PrvImage")) { System.out.println("없음  " + f.getName()); continue; }
                byte[] d;
                try (DocumentInputStream in = fs.createDocumentInputStream("PrvImage")) { d = in.readAllBytes(); }
                String ext = d.length > 3 && d[0] == (byte) 0x89 ? "png" : d.length > 2 && d[0] == 'G' ? "gif" : d.length > 1 && d[0] == 'B' ? "bmp" : "bin";
                String base = f.getName().replaceFirst("(?i)\\.hwp$", "");
                Files.write(new File(outDir, base + "." + ext).toPath(), d);
                System.out.println(ext + " " + d.length + "  " + f.getName());
            } catch (Exception e) {
                System.out.println("오류 " + f.getName() + " " + e);
            }
        }
    }
}
