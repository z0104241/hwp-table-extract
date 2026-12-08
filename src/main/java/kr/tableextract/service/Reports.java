package kr.tableextract.service;

import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 변환 리포트/이력 내보내기(CSV, HTML). */
public final class Reports {
    private Reports() { }

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static String fmtTime(long ms) {
        if (ms <= 0) return "";
        if (ms < 1000) return ms + "ms";
        if (ms < 60_000) return String.format("%.1f초", ms / 1000.0);
        return (ms / 60_000) + "분 " + (ms % 60_000 / 1000) + "초";
    }

    public static String fmtSize(long b) {
        if (b <= 0) return "";
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format("%.0f KB", b / 1024.0);
        return String.format("%.1f MB", b / 1024.0 / 1024.0);
    }

    private static String csv(String s) {
        if (s == null) s = "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    private static String ts(long t) {
        return t <= 0 ? "" : LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(t), java.time.ZoneId.systemDefault()).format(DT);
    }

    public static void exportCsv(List<ConvertJob> jobs, Path out) throws IOException {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("파일,폴더,상태,시트 수,그림 수,소요 시간(ms),결과 크기(byte),경고 수,결과 파일,메시지\r\n");
        for (ConvertJob j : jobs) {
            sb.append(csv(j.source.getName())).append(',').append(csv(j.source.getParent())).append(',')
                    .append(csv(j.status.label)).append(',').append(j.tableCount).append(',').append(j.pictureCount).append(',')
                    .append(j.elapsedMs).append(',').append(j.outputBytes).append(',').append(j.warnings.size()).append(',')
                    .append(csv(j.output == null ? "" : j.output.getPath())).append(',').append(csv(j.message)).append("\r\n");
        }
        Files.writeString(out, sb, StandardCharsets.UTF_8);
    }

    public static void exportHistoryCsv(List<History.Entry> list, Path out) throws IOException {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("시각,파일,상태,시트 수,그림 수,소요 시간(ms),결과 크기(byte),경고 수,결과 파일,메시지\r\n");
        for (History.Entry e : list) {
            sb.append(csv(ts(e.time))).append(',').append(csv(e.file)).append(',').append(csv(statusLabel(e.status))).append(',')
                    .append(e.sheets).append(',').append(e.pictures).append(',').append(e.elapsedMs).append(',').append(e.bytes).append(',')
                    .append(e.warnings).append(',').append(csv(e.output)).append(',').append(csv(e.message)).append("\r\n");
        }
        Files.writeString(out, sb, StandardCharsets.UTF_8);
    }

    public static String statusLabel(String name) {
        try { return JobStatus.valueOf(name).label; } catch (Exception e) { return name; }
    }

    private static String h(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public static void exportHtml(List<ConvertJob> jobs, Path out) throws IOException {
        int ok = 0, none = 0, fail = 0, warn = 0;
        for (ConvertJob j : jobs) {
            if (j.status == JobStatus.DONE) ok++;
            else if (j.status == JobStatus.NO_TABLE) none++;
            else if (j.status == JobStatus.FAILED) fail++;
            if (!j.warnings.isEmpty()) warn++;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"ko\"><head><meta charset=\"UTF-8\"><title>변환 리포트</title><style>")
                .append("body{font-family:'맑은 고딕','Segoe UI',sans-serif;margin:32px;color:#242424;background:#f6f6f8}")
                .append("h1{font-size:22px;margin:0 0 4px}.sub{color:#616166;margin-bottom:20px}")
                .append(".cards{display:flex;gap:12px;margin-bottom:20px}.c{background:#fff;border:1px solid #e1e1e6;border-radius:8px;padding:12px 18px}")
                .append(".c b{display:block;font-size:24px}table{border-collapse:collapse;width:100%;background:#fff;border:1px solid #e1e1e6}")
                .append("th,td{padding:8px 10px;border-bottom:1px solid #eee;text-align:left;font-size:13px;vertical-align:top}th{background:#fafafa}")
                .append(".s{border-radius:10px;padding:2px 8px;font-size:12px;white-space:nowrap}")
                .append(".DONE{background:#dff6dd;color:#107c10}.FAILED{background:#fde7e9;color:#c50f1f}.NO_TABLE{background:#fff4ce;color:#9d5d00}")
                .append(".WAITING,.CANCELED,.SKIPPED,.RUNNING{background:#ededf0;color:#616166}.w{color:#9d5d00}.f{color:#8e8e95;font-size:12px}")
                .append("</style></head><body><h1>HWP 표 → Excel 변환 리포트</h1><div class=\"sub\">")
                .append(h(LocalDateTime.now().format(DT))).append(" · ").append(h(AppInfo.NAME)).append(' ').append(h(AppInfo.VERSION)).append("</div>")
                .append("<div class=\"cards\"><div class=\"c\">전체<b>").append(jobs.size()).append("</b></div>")
                .append("<div class=\"c\">완료<b>").append(ok).append("</b></div><div class=\"c\">표 없음<b>").append(none).append("</b></div>")
                .append("<div class=\"c\">실패<b>").append(fail).append("</b></div><div class=\"c\">경고 있음<b>").append(warn).append("</b></div></div>")
                .append("<table><tr><th>파일</th><th>상태</th><th>시트</th><th>그림</th><th>소요</th><th>크기</th><th>결과 / 메시지</th></tr>");
        for (ConvertJob j : jobs) {
            sb.append("<tr><td>").append(h(j.source.getName())).append("<div class=\"f\">").append(h(j.source.getParent())).append("</div></td>")
                    .append("<td><span class=\"s ").append(j.status.name()).append("\">").append(h(j.status.label)).append("</span></td>")
                    .append("<td>").append(j.isFinished() ? String.valueOf(j.tableCount) : "").append("</td><td>").append(j.pictureCount).append("</td>")
                    .append("<td>").append(h(fmtTime(j.elapsedMs))).append("</td><td>").append(h(fmtSize(j.outputBytes))).append("</td><td>")
                    .append(h(j.output != null ? j.output.getPath() : j.message));
            for (String w : j.warnings) sb.append("<div class=\"w\">⚠ ").append(h(w)).append("</div>");
            sb.append("</td></tr>");
        }
        sb.append("</table></body></html>");
        Files.writeString(out, sb, StandardCharsets.UTF_8);
    }
}