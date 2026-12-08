package kr.tableextract.ui;

import kr.tableextract.model.ConvertJob;

import java.util.List;

/** 큐 항목에 대한 동작(우클릭 메뉴, 상세 패널 버튼이 공유). 구현: MainFrame. */
public interface JobActions {
    void openOutput(ConvertJob j);
    void revealOutput(ConvertJob j);
    void openSource(ConvertJob j);
    void revealSource(ConvertJob j);
    void copyOutputPath(ConvertJob j);
    void copySourcePath(ConvertJob j);
    void retry(List<ConvertJob> jobs);
    void remove(List<ConvertJob> jobs);
    void convert(List<ConvertJob> jobs);
}