package kr.tableextract.model;

public enum JobStatus {
    WAITING("대기"), RUNNING("변환 중"), DONE("완료"), NO_TABLE("표 없음"), FAILED("실패"), CANCELED("취소"), SKIPPED("건너뜀");

    public final String label;
    JobStatus(String label) { this.label = label; }
}