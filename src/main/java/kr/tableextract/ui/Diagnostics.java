package kr.tableextract.ui;

import kr.tableextract.config.Settings;
import kr.tableextract.service.AppInfo;
import kr.tableextract.service.AppLog;

import java.util.List;

/** "진단 정보 복사" 내용. 경로 외의 개인정보는 넣지 않는다. */
public final class Diagnostics {
    private Diagnostics() { }

    public static String text(Settings s, String queueSummary) {
        StringBuilder sb = new StringBuilder();
        sb.append(AppInfo.NAME).append(' ').append(AppInfo.VERSION);
        if (!AppInfo.BUILD_DATE.isEmpty()) sb.append(" (빌드 ").append(AppInfo.BUILD_DATE).append(')');
        sb.append('\n');
        sb.append("OS: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version")).append(' ').append(System.getProperty("os.arch")).append('\n');
        sb.append("Java: ").append(System.getProperty("java.version")).append(" (").append(System.getProperty("java.vendor")).append(")\n");
        Runtime rt = Runtime.getRuntime();
        sb.append("메모리: 최대 ").append(rt.maxMemory() / 1024 / 1024).append("MB, CPU 코어 ").append(rt.availableProcessors()).append('\n');
        sb.append("화면 배율: ").append(java.awt.Toolkit.getDefaultToolkit().getScreenResolution()).append(" dpi\n");
        sb.append("\n[설정]\n");
        sb.append("출력: ").append(s.outputSameAsSource ? "원본과 같은 폴더" : s.outputDir).append(", 충돌=").append(s.conflict)
                .append(", 구조유지=").append(s.keepStructure).append(", 템플릿=").append(s.nameTemplate).append('\n');
        var o = s.options;
        sb.append("옵션: 쪽표합치기=").append(o.mergePageTables).append(", 번호=").append(o.prefixNumber).append(", 시트명=").append(o.sheetNaming)
                .append(", 꼬리말=").append(o.includeFooter).append(", 밖숨기기=").append(o.hideOutside).append(", 그림=").append(o.includePictures)
                .append(", 서식=").append(o.keepFormatting).append('\n');
        sb.append("성능: 동시 처리 ").append(s.threads).append(", 테마=").append(s.theme).append(", 글자 ").append(s.fontScale).append("%\n");
        if (queueSummary != null && !queueSummary.isBlank()) sb.append("\n[큐]\n").append(queueSummary).append('\n');
        List<String> errs = AppLog.recentErrors(5);
        sb.append("\n[최근 경고/오류]\n");
        if (errs.isEmpty()) sb.append("(없음)\n");
        for (String e : errs) sb.append(e).append('\n');
        return sb.toString();
    }
}