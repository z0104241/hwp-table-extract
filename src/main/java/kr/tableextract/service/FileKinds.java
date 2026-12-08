package kr.tableextract.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** 입력 파일 종류 판별과 폴더 탐색. */
public final class FileKinds {
    private FileKinds() { }

    public static boolean isHwp(File f) { return f.getName().toLowerCase(Locale.ROOT).endsWith(".hwp"); }
    public static boolean isHwpx(File f) { return f.getName().toLowerCase(Locale.ROOT).endsWith(".hwpx"); }

    /** 폴더 탐색 결과. */
    public static final class Scan {
        public final List<File> hwp = new ArrayList<>();
        public int hwpx;
        public int other;
        public void add(Scan o) { hwp.addAll(o.hwp); hwpx += o.hwpx; other += o.other; }
    }

    /** 파일 또는 폴더 하나에서 .hwp 를 모은다. .hwpx 는 개수만 센다. 임시 파일(~$...)은 무시. */
    public static Scan scan(File path, boolean subfolders) {
        Scan r = new Scan();
        if (path.isDirectory()) {
            try (Stream<Path> s = subfolders ? Files.walk(path.toPath(), 32) : Files.list(path.toPath())) {
                s.filter(Files::isRegularFile).sorted().forEach(p -> classify(p.toFile(), r));
            } catch (IOException | RuntimeException ignored) { }
        } else classify(path, r);
        return r;
    }
    private static void classify(File f, Scan r) {
        if (f.getName().startsWith("~$")) return;
        if (isHwp(f)) r.hwp.add(f);
        else if (isHwpx(f)) r.hwpx++;
        else r.other++;
    }
}