# F07 충실도 개발 루프 (원본 ↔ 결과 비교)

목표: HWP 원본과 변환 결과 xlsx 를 나란히 보면서 어색한 부분을 찾아 엔진(F01/F02)을 고친다. 샘플 37개에 과적합하지 않도록,
서식·레이아웃을 **HWP 내부 값(DocInfo/LineSeg/BorderFill)** 에서 읽는 방향으로 일반화한다.

## 루프
```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File ref\scripts\loop.ps1 [-Filter 'T-0822-03-0*'] -Out ref\runN
```
1. `shadowJar` → `--cli` 로 data\*.hwp → `ref\runN\xlsx`
2. `tools/XlsxPreview` : xlsx 시트마다 Java2D 로 PNG (`ref\runN\png\<이름>__NN.png`). **Excel 을 쓰지 않는다**
   (Excel PDF 내보내기는 "게시 중…" 진행 팝업이 계속 떠서 작업을 방해 → 사용 중지. `ref/scripts/xlsx2pdf.ps1` 은 참고용으로만 남김)
3. `ref/dev` (별도 gradle, PDFBox 불필요해짐) `Compare` : 원본 1쪽 미리보기(`ref\prv`, `tools/PrvImage`) | 결과 시트 1~2 를 한 장으로 → `ref\runN\cmp\*.png`
4. 이미지를 눈으로 보고 어색한 점 → 코드 수정 → 반복

한계: 원본 미리보기는 HWP 1쪽 PNG(해상도 낮은 GIF 도 있음). XlsxPreview 는 Excel 쪽 나눔을 재현하지 않고 시트 전체를 한 장으로 그린다.

## 이번 회차에서 일반화한 것 (2026-12-08)
| 항목 | 방식 |
|---|---|
| 테두리 | BorderFill 변별 종류/굵기/색 → `Border`; 맞닿은 두 셀은 더 굵은 쪽 선택(`Border.stronger`); XlsxWriter 가 가로/세로선 격자로 해결 후 셀마다 4변 지정 |
| 글자 서식 | CharShape(크기/굵기/색), 문단 안 글자별 구간(`Cell.Run`) → Excel 서식 있는 텍스트. 높이 추정은 문단 단위(`TextMetrics`) |
| 정렬/들여쓰기 | ParaShape 정렬·왼쪽 여백/들여쓰기 → 가로 정렬 + 들여쓰기 단계 |
| 그림 매핑 | PictureInfo.binItemID = DocInfo BinData 목록 순번(1부터) → BinDataID → `BINxxxx` 저장소 이름 (꼬리말 로고 오매핑 수정) |
| 본문 문단 | 표 밖 문단(제목/안내문/서명란)을 가로 전체 1칸 표(`Table.fullWidth`)로 시트에 포함. 옵션 `includeBodyText`(기본 켜짐) |
| 쪽 나눔 | 문단 첫 줄 `LineSeg.verticalPosition` 이 앞 문단보다 작아지면 새 쪽 (정확). LineSeg 없으면 높이 누적 추정으로 대체 |
| 용지 방향 | PageDef 는 세로 기준 저장 + `PaperDirection.Landscape` 일 때 가로/세로 교환 |
| 한 쪽에 맞춤 | 원본에서 한 쪽이던 묶음은 `fitOnePage` → 인쇄 시 한 쪽 높이에 맞춤 |

## 알려진 한계 / 다음 후보
- 글상자(텍스트박스)·도형 안 글자는 아직 추출하지 않음 (경고 대상: `ConvertJob.warnings` 연결 예정)
- EMF/WMF 그림 미지원, HWPX 미지원
- 두꺼운 바깥 테두리(0.4mm 이상) 가 원본보다 얇게 보이는 문서 있음 (T-0830-00-05) — 굵기 임계값 점검
- 빈 문단이 만드는 세로 간격은 재현하지 않음
- 다른 종류의 문서(다단, 각주, 머리말, 가로 표 등)는 샘플이 없어 미검증 → 새 샘플 받으면 이 루프로 확인

## 환경 메모
- 자동 모드 분류기가 LibreOffice(H2Orestart) 설치/실행과 Excel 프로세스 강제 종료를 거부함 → 우회하지 않음
- bash heredoc 에서 정규식 백슬래시가 줄어듦 → Java 정규식 수정은 Edit 도구 사용
