# table_extract 문서 인덱스

HWP 파일의 표(table)를 추출해 Excel(xlsx)로 변환하는 Windows GUI 프로그램(exe).

## 이어서 작업하는 사람(서브에이전트/다른 세션)은 이 순서로 읽으세요
1. [01-plan.md](01-plan.md) — 목표, 확정된 요구사항, 기술 스택, 아키텍처, 마일스톤
2. [02-excel-format.md](02-excel-format.md) — 산출물 xlsx 양식 분석 결과(스타일 규격)
3. [03-checklist.md](03-checklist.md) — 전체 진행 체크리스트 (**작업 후 반드시 갱신**)
4. [features/](features/) — 기능별 문서 (설계 + 구현 기록 + 기능별 체크리스트)
   - GUI: 디자인 근거 [F04-ui-design.md](features/F04-ui-design.md), 구현/구조/단축키/설정 키 [F04-gui.md](features/F04-gui.md)

## 문서 규칙
- 작업 전: 해당 기능 문서의 "설계"를 읽는다. 없으면 먼저 작성한다.
- 작업 후: 기능 문서의 "구현 기록"(변경 파일, 결정 사항, 알려진 이슈)과 03-checklist.md를 갱신한다.
- 계획과 달라진 결정은 01-plan.md의 "결정 로그"에 날짜와 함께 추가한다.
- 샘플 데이터: `data/` (HWP 37, xlsx 15 등). **전부 읽지 말 것.** 기준 파일은
  `data/T-0711-00-01 채용 시 안전보건교육 (근로자).hwp` 1개.
