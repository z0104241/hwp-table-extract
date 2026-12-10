# F02. xlsx 작성기

상태: 완료 (2026-12-07)

## 목표
`List<Table>` → 파일 1개, 표당 시트 1개 xlsx. 양식은 [02-excel-format.md](../02-excel-format.md).

## 설계
- Apache POI XSSF. `ExcelStyleSpec`에 폰트/테두리색/채움색/여백/용지 상수화(양식 변경 용이).
- 시트명 규칙·중복 처리, 병합 복원, 열너비/행높이 환산(실측 보정), 인쇄 설정.
- 표가 0개인 문서: xlsx 생성 안 함, 상태 '표 없음'(완료와 구분).
- 출력 파일명 충돌: 설정(덮어쓰기/번호 붙이기).

## 구현 기록 (작업 후 갱신)
- 변경 파일: (없음)
- 결정 사항: (없음)
- 알려진 이슈: (없음)

## 체크리스트
- [x] ExcelStyleSpec
- [x] 시트/셀/병합 작성
- [x] 열너비·행높이 환산 보정
- [x] 인쇄 설정(A4, 가로중앙, 눈금선 숨김)
- [x] 시트명 검증 로직
- [x] 단위 테스트(생성 xlsx를 POI로 다시 읽어 병합/값 검증)

## 구현 기록 (2026-12-07)
- 파일: `excel/XlsxWriter.java`(스타일 상수 = ExcelStyleSpec 역할), `excel/SheetNamer.java`
- 시트명: 제목 있으면 `N_제목`, 없으면 `표N`, 중첩은 `-내부k` 접미. 31자·금지문자·중복(`_2`) 처리.
- 열폭: HWPUNIT/75 = px → (px-5)/7 문자폭. 행높이: HWPUNIT/100 pt. 합계 폭 56000 초과 시 가로 인쇄.
- 글줄바꿈/24자 초과 텍스트는 좌측 정렬, 나머지 가운데. 값은 항상 문자열.
- 실제 Excel에서 시각 확인은 아직 안 함 → 사용자 확인 필요.

## 변경 (2026-12-07 3차) — HWP 서식 재현 + 그림 + 꼬리말  (사용자 확정: HWP 재현 / 꼬리말은 행으로 / 모든 시트)
근거: [02-excel-format.md](../02-excel-format.md) "2차 분석".
- **글자 서식**: `Cell.fontPt/bold/fontRgb`를 HWP 셀의 첫 글자 문단 CharShape에서 읽음(`HwpTableExtractor.applyFormat`).
  정렬은 문단모양(`ParaShape.property1.alignment`: Left/Justify→LEFT, Center, Right, Distribute/Divide→DISTRIBUTED), 세로정렬은 셀 `TextVerticalAlignment`. 
  없으면 기존 휴리스틱(긴 글/줄바꿈=좌측, 그 외 가운데).
- **그림**: 셀 문단 안의 `ControlPicture` → `docInfo` BinItemID → `BinData` 의 `BIN%04X.*` 임베디드 데이터 → `Img`. 
  xlsx에는 HWP 표시 크기(HWPUNIT/75=px)로 넣되 셀 영역보다 크면 비율 유지 축소, 빈 셀이면 중앙 배치. PNG/JPEG는 그대로, BMP/GIF는 PNG로 변환, EMF/WMF는 미지원(건너뜀).
- **꼬리말**: Section 문단의 `Footer` 컨트롤 중 문서코드(파일명 `T-xxxx-xx-xx`)가 들어있는 것 우선(없으면 마지막). 쪽번호만 있는 꼬리말은 무시.
  텍스트는 3칸 이상 공백으로 분리 → 좌(`[ISO45001 서식] T-…_Rev0`), 우(`A4(210mm×297mm)`). 
  시트 맨 아래에 `스페이서 6.6pt 행 + 꼬리 행(로고 | 문서코드 | A4표기, 8pt)` 추가. **중첩 표 시트 포함 모든 시트에** 적용.
- 검증: T-0711-00-01 — 18pt 굵게 제목, 표 안 로고 + 꼬리말 로고(2개), 모든 시트에 꼬리말. 꼬리말 로고는 `data/T-08*.xlsx` 하단 로고와 바이트 동일(MD5 319841FA).
- 알려진 한계: 셀 안 글자 크기가 혼합된 경우 **첫 글자 서식만** 반영. 글자 단위(부분 굵게/색) 리치텍스트는 미지원. Excel에서의 실제 모습은 사용자 확인 필요.

## 변경 (2026-12-07 4차) — 내용 밖 숨기기
요청: 원본 xlsx 양식처럼 내용 위아래(밖)는 숨김. 원본 분석(`T-08*.xlsx`): 명시적 hidden 행은 없고 **보기 모드가 페이지 나누기 미리보기**(내용 밖 회색), 한 파일(T-0829)만 오른쪽 열을 hidden 처리.
- 구현(`XlsxWriter.hideOutsideContent`): ① 인쇄 영역 = 내용(꼬리 행 포함) ② `sheetFormatPr zeroHeight=true` → 명시한 행 밖(아래 모든 행) 숨김(그래서 모든 행에 명시적 높이 부여) 
  ③ 내용 오른쪽 열(`cols+1`~16384) hidden ④ 보기 모드 `pageBreakPreview`.
- 위쪽은 내용이 1행부터 시작하므로 숨길 행 없음.
- 테스트: `ExtractAndWriteTest.reflectsFontsLogosAndFooter` 에 zeroHeight/숨김 열/인쇄영역/보기 모드 검증 포함.
- 한계: 사용자가 내용 아래에 행을 추가하려면 행 숨기기 해제 필요(원본 양식과 동일 동작). 숨김은 끝까지(XFD열·1,048,576행)라 해제하면 엑셀 최대 범위가 모두 나타난다 — 2026-12-10 사용자 확인: 이 동작 유지, 설정 화면 툴팁으로 안내. 바꾸려면 옵션 "숨기지 않기"(인쇄영역+쪽 나누기 미리보기만) 또는 "주변 일부만 숨기기"가 대안.

## 변경 (2026-12-10) — 내용 밖 행·열 숨기기 기능 제거
사유: 숨김이 끝까지(XFD열·1,048,576행)라 엑셀에서 해제하면 최대 범위가 전부 나타남. 구조적으로 "표 주변 일부만" 숨기고 나머지를 없앨 방법이 없다(엑셀 격자는 항상 전체).
- `XlsxOptions.hideOutside`, 프리셋 키 `p.<id>.hide`, 설정 키 `opt.hideOutside`, 설정 화면 체크박스 삭제. (옛 설정 파일의 해당 키는 무시됨)
- 이제 항상: 인쇄 영역 = 내용(꼬리 행 포함) + 보기 모드 `pageBreakPreview`(내용 밖은 회색). 행·열은 숨기지 않고 `zeroHeight` 도 쓰지 않는다. `XlsxWriter.setPrintView`.
- 위 "4차" 절의 숨김 구현(②③)은 폐기됨. 테스트는 숨김이 없음을 검증하도록 변경.
