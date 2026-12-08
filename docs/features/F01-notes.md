# F01 탐색 노트 — `T-0711-00-01 채용 시 안전보건교육 (근로자).hwp`

원본 덤프: [F01-dump-T-0711-00-01.txt](F01-dump-T-0711-00-01.txt) (재생성: 아래 "도구")

## 구조 요약
- Section 1개, 최상위 문단 14개. 표는 **최상위 7개 + 중첩 1개**(P3의 3번째 행 5열 셀 안, 4x2 표).
- 표 앞뒤 문단(P2, P5, P7 …)은 **모두 빈 문단**. 즉 "표 앞 문단 제목"은 이 문서군에서 비어 있음.
- 표 목록(최상위): 
  | # | 크기 | 내용 |
  |---|---|---|
  | 1 | 3x8 | 문서 제목 "채용 시 안전보건교육 (근로자)" + 결재란(작성/검토/승인) + 현장명 |
  | 2 | 7x8 | 교육 개요(관련법규, 일시, 인원, 장소, 내용 …) — **셀 안에 중첩 표(4x2)** |
  | 3 | 21x8 | 안전보건 교육 참석자 명부 (NO/직종/성명/서명 ×2열) |
  | 4 | 1x2 | |
  | 5 | 4x7 | 사진대지 형태(사진내용/일시) |
  | 6 | 1x2 | "안전보건 교육 내용" |
  | 7 | 1x1 | 안내 문구 박스 |
- 병합: `ListHeaderForCell`의 `rowSpan/colSpan`, 위치 `rowIndex/colIndex` 로 정확히 복원 가능. 
  (예: 1번 표 결재란은 `span=3x1`, `span=2x2` 등 병합 다수)
- 셀 폭/높이: HWPUNIT(1/7200 inch). 예: 표3 열폭 2511~8998, 행높이 3248.

## hwplib API 메모 (v1.1.11)
- `HWPReader.fromFile(String)` → `HWPFile` → `getBodyText().getSectionList()` (`Section`)
- `Section`, `ParagraphList`(셀 내부)는 공통 인터페이스 `ParagraphListInterface` (`getParagraphCount/getParagraph`).
- 표 컨트롤: `paragraph.getControlList()` 중 `getType()==ControlType.Table` → `ControlTable`
  - `getTable().getRowCount()/getColumnCount()`, `getRowList()` → `Row.getCellList()` → `Cell`
  - `Cell.getListHeader()`: `getRowIndex/getColIndex/getRowSpan/getColSpan/getWidth/getHeight/getBorderFillId`
  - `Cell.getParagraphList()`: 셀 내부 문단들. 문단 텍스트 `p.getText().getNormalString(0)` (null 체크 필요)
  - 셀 안 문단의 컨트롤을 다시 순회하면 중첩 표 발견.
- **주의: 한글 출력은 Gradle stdout을 거치면 깨진다** → 항상 파일로 UTF-8 출력 (덤프 도구는 파일 출력).
- 배경색: `getBorderFillId()` → `docInfo.getBorderFillList()` 로 조회 가능(F02에서 사용 예정).

## 결정 (제안 — 사용자 의견 있으면 변경)
1. (구) **시트명 결정 우선순위**: (a) 표 바로 앞의 비어있지 않은 문단 텍스트 → (b) 없으면 표 첫 행의 첫 번째 비어있지 않은 셀 텍스트 → (c) 없으면 `표N`. 
   위 문서는 (a)가 전부 비어 있어 (b)로 떨어짐: "채용 시 안전보건교육 (근로자)", "관련법규", "안전보건 교육 참석자 명부" 식.
   (b)는 `관련법규`처럼 표의 제목이 아닌 값이 나올 수 있으므로, 길이/패턴 휴리스틱 + `표N` 접두 병기 (`2_관련법규`) 를 F02에서 검토.
   → 시트명 중복 방지를 위해 항상 `N_` 순번 접두를 붙이는 안이 가장 안전.
2. **중첩 표**: 부모 시트와 분리하여 별도 시트(`{부모시트명}-내부1`)로 저장. 부모 셀 텍스트에는 중첩 표 내용을 넣지 않음.
3. 그림이 들어갈 빈 셀(사진대지 등)은 빈 문자열로 둠 (v1 범위 외).

## 도구
`HwpDump` (src/main/java/kr/tableextract/tools/HwpDump.java):
```
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot
gradlew.bat dump -Pf="data/<파일>.hwp" -Po="<출력.txt>"
```
