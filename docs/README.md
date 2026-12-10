# table_extract 문서 인덱스

HWP 파일의 표(table)를 추출해 Excel(xlsx)로 변환하는 Windows GUI 프로그램(exe).

## 현재 상태 (v0.3.0)
- 배포본: `release/table_extract_v0.3.0.zip` (약 66.6MB, JRE 포함 — Java 설치 불필요). 풀어서 `table_extract.exe` 실행.
- 변환 규칙: HWP 1개 → xlsx 1개, 쪽 묶음당 시트 1개, 모든 시트에 꼬리말. 기본 출력 폴더는 다운로드.
- 원본 서식 재현: 테두리(종류·굵기·색), 글꼴/크기/굵기/색 혼합, 문단 정렬·들여쓰기, 병합 셀, 그림(로고), 원본과 같은 쪽 나눔, 표 밖 제목·안내문(옵션).
- GUI: 라이트/다크 테마, 파일 큐 + 상세 패널, 프리셋, 일시정지/재시도, 이력·로그, 리포트 내보내기.
- 알려진 한계: 글상자·도형 안 글자(경고 표시), EMF/WMF 그림, HWPX(미지원), 일부 굵은 바깥 테두리 굵기, 샘플에 없는 문서 종류(다단, 각주, 가로 표 등) 미검증.

## 빌드 / 실행 / 검증
| 목적 | 명령 |
|---|---|
| exe 빌드 | `powershell -File scripts/build-exe.ps1` → `dist/table_extract/table_extract.exe` |
| CLI 변환 | `table_extract.exe --cli <hwp또는폴더> ...` |
| 충실도 루프 (원본↔결과 비교 PNG, Excel 불필요) | `powershell -NoProfile -ExecutionPolicy Bypass -File ref\scripts\loop.ps1 -Out ref\runN` → `ref\runN\cmp\*.png` |

## 이어서 작업하는 사람(서브에이전트/다른 세션)은 이 순서로 읽으세요
1. [01-plan.md](01-plan.md) — 목표, 확정된 요구사항, 기술 스택, 아키텍처, 마일스톤
2. [02-excel-format.md](02-excel-format.md) — 산출물 xlsx 양식 분석 결과(스타일 규격)
3. [03-checklist.md](03-checklist.md) — 전체 진행 체크리스트 (**작업 후 반드시 갱신**)
4. [features/](features/) — 기능별 문서 (설계 + 구현 기록 + 기능별 체크리스트)
   - GUI: 디자인 근거 [F04-ui-design.md](features/F04-ui-design.md), 구현/구조/단축키/설정 키 [F04-gui.md](features/F04-gui.md)
   - 충실도 개선 루프(원본과 비교해 고치는 방법·알려진 한계): [F07-fidelity-loop.md](features/F07-fidelity-loop.md)
   - 자동 업데이트(GitHub 릴리스 조회/적용/릴리스 올리는 법): [F08-auto-update.md](features/F08-auto-update.md)

## 문서 규칙
- 작업 전: 해당 기능 문서의 "설계"를 읽는다. 없으면 먼저 작성한다.
- 작업 후: 기능 문서의 "구현 기록"(변경 파일, 결정 사항, 알려진 이슈)과 03-checklist.md를 갱신한다.
- 계획과 달라진 결정은 01-plan.md의 "결정 로그"에 날짜와 함께 추가한다.
- 샘플 데이터: `data/` (HWP 37, xlsx 15 등). **전부 읽지 말 것.** 기준 파일은
  `data/T-0711-00-01 채용 시 안전보건교육 (근로자).hwp` 1개.
- 비교용 산출물(`ref/run*`, `out*`)은 git 추적 대상이 아니다.
- 개발 중 Excel 을 띄우지 말 것(PDF 내보내기 시 "게시 중…" 팝업이 사용자 작업을 방해함). 미리보기는 `tools/XlsxPreview` 사용.
