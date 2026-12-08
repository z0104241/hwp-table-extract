package kr.tableextract.model;

import java.io.File;

public class ConvertJob {
    public final File source;
    public volatile JobStatus status = JobStatus.WAITING;
    public volatile int tableCount;
    public volatile String message = "";
    public volatile File output;

    public ConvertJob(File source) { this.source = source; }
}
