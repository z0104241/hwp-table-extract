package kr.tableextract.model;

import java.io.File;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ConvertJob {
    public final File source;
    public volatile JobStatus status = JobStatus.WAITING;
    /** 변환된 시트(=쪽 묶음) 개수. 이전 이름 호환. */
    public volatile int tableCount;
    public volatile String message = "";
    public volatile File output;
    /** 변환 소요 시간(ms). 미실행이면 0. */
    public volatile long elapsedMs;
    /** 결과 xlsx 크기(byte). */
    public volatile long outputBytes;
    /** 원본 HWP 안에서 찾은 그림 개수(결과에 들어간 수). */
    public volatile int pictureCount;
    /** 변환 중 알게 된 주의사항(누락된 글상자·도형, 건너뛴 그림 등). 비어 있으면 깨끗한 변환. */
    public final List<String> warnings = new CopyOnWriteArrayList<>();

    public ConvertJob(File source) { this.source = source; }

    public void reset() {
        status = JobStatus.WAITING; message = ""; output = null; tableCount = 0;
        elapsedMs = 0; outputBytes = 0; pictureCount = 0; warnings.clear();
    }
}
