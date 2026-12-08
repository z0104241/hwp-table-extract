# 03. 전체 체크리스트

작업 후 이 파일과 해당 기능 문서를 함께 갱신한다. (✅ 완료 / 🔄 진행 / ⬜ 미착수)

## 계획 단계
- [x] 요구사항 확정 (파일당 xlsx 1개, 표당 시트 1개, GUI, exe)
- [x] 기술 스택 결정 (Java 단일, hwplib, POI, Swing, jpackage) — [01-plan.md](01-plan.md)
- [x] 산출 xlsx 양식 분석 — [02-excel-format.md](02-excel-format.md)
- [x] 사용자 확인 완료 (스타일 참고용, 시트명=앞 문단 제목, 표 없음 허용, JDK 설치 승인)

## 구현 단계
| 기능 | 문서 | 상태 |
|---|---|---|
| F00 개발환경/골격 | [F00](features/F00-setup.md) | ✅ |
| F01 HWP 표 추출 | [F01](features/F01-hwp-extract.md) | ✅ |
| F02 xlsx 작성 (서식·로고·꼬리말 포함) | [F02](features/F02-xlsx-writer.md) | ✅ Excel 시각 확인 필요 |
| F03 변환 서비스 | [F03](features/F03-convert-service.md) | ✅ |
| F04 GUI | [F04](features/F04-gui.md) | 🔄 수동 확인 필요 |
| F05 일괄 검증 | [F05](features/F05-batch-validation.md) | ✅ 일괄 변환 완료 (눈 대조 대기) |
| F06 exe 패키징 | [F06](features/F06-packaging.md) | 🔄 클린 PC 검증 필요 |
| F07 충실도 개발 루프 (원본↔결과 비교) | [F07](features/F07-fidelity-loop.md) | 🔄 진행 중 (run4 기준 37개 육안 양호) |


## 테스트 범위
우선 `data/T-0711-00-0x*.hwp` 문서들만 사용. 나머지는 F05에서.

## 다음 할 일
- [ ] 사용자가 exe 실행 → 파일 추가/변환/설정 수동 테스트, 결과 xlsx를 Excel에서 열어 시각 확인 (F02/F04)
- [x] 나머지 hwp 29개 일괄 검증 (F05) — 전부 완료, 한계는 F05 문서 표 참고. 눈 대조(Excel)는 사용자 확인 대기
- [ ] JRE 축소(jlink), 아이콘, 배포 zip (F06)
- [ ] Excel에서 `out3/*.xlsx` 열어 로고 위치/크기, 글자 크기, 꼬리 행 확인 → 어색한 부분 피드백 (F02)
- [ ] EMF/WMF 그림 지원 여부 결정 (다른 문서에서 필요 시)
- [x] 중첩표 인라인 펼치기 + 떠 있는 표 겹치기 (T-0822-03-04) — F01 문서 '변경 2026-12-07' 참고
