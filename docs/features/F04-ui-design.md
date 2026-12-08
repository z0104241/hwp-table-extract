# F04. UI 디자인 근거 (엔터프라이즈 톤)

작성: 2026-12-08. GUI 리디자인(브랜치 `ui-redesign`)의 디자인 결정과 그 근거.

## 1. 리서치 요약

| 주제 | 결론 | 참고 |
|---|---|---|
| Microsoft Fluent 2 | 색은 neutral(면/글자) + brand(강조) + shared(상태색) 3계열. UI 대부분은 중립 회색, 강조색은 "누를 수 있는 것/선택됨"에만 쓴다. 서체는 Segoe UI(한글 Windows는 맑은 고딕으로 폴백), 간격은 4px 기반(2·4·8·12·16·20·24·32), 모서리 반경 소(2)·중(4)·큰 컨테이너(8). | <https://fluent2.microsoft.design/color> · <https://fluent2.microsoft.design/typography> · <https://fluent2.microsoft.design/design-tokens> |
| 배치 변환/업로드 큐 UX | 큐가 항상 보이고, 파일별 상태가 한눈에 보이며, 부분 성공을 정직하게 표시하고, 재시도는 실패 항목에만 적용한다. 대기 중인 항목은 취소할 수 있지만 처리 중인 항목은 끝까지 마친다(안전 종료). 전체 진행률 + 일시정지/재개/취소/재시도 제어를 한 줄에 둔다(Uppy status bar, Kaltura 업로드 관리, Filestack 큐 가이드). | <https://blog.filestack.com/bulk-upload-ui-queues-partial-success/> · <https://uppy.io/docs/status-bar/> · <https://knowledge.kaltura.com/help/monitor-manage-uploads> |
| FlatLaf | `FlatLaf.setGlobalExtraDefaults(Map)` 로 `@accentColor`, `Component.arc`, `ScrollBar.*` 등 UI 기본값을 테마 전환 시에도 유지. 아이콘은 `FlatSVGIcon` + `ColorFilter` 로 테마 색에 맞춰 재채색. 버튼은 `FlatClientProperties.STYLE`로 개별 스타일. | <https://www.formdev.com/flatlaf/how-to-customize/> · <https://www.formdev.com/flatlaf/properties-files/> · FlatSVGIcon javadoc |
| 일반 패턴 | PowerToys/Acrobat 일괄 처리/OneDrive 업로드 목록처럼 "상단 명령 막대 + 중앙 목록 + 우측 상세/하단 요약" 구조, 빈 상태에는 점선 드롭존과 주 행동 버튼 하나. | (일반 지식, 위 자료와 교차 확인) |

## 2. 채택한 디자인 토큰

### 팔레트 (Fluent 2 neutral 기반)
| 토큰 | 라이트 | 다크 |
|---|---|---|
| 창 배경 `bg` | `#F3F3F5` | `#1B1B1D` |
| 카드 `card` | `#FFFFFF` | `#262628` |
| 테두리 `border` | `#E1E1E6` | `#3A3A3E` |
| 연한 구분선 `divider` | `#EEEEF1` | `#303034` |
| 글자 `text` | `#242424` | `#F2F2F4` |
| 보조 글자 `muted` | `#616166` | `#A9A9B0` |
| 비활성/힌트 `faint` | `#8E8E95` | `#7B7B82` |
| 강조색 (기본 Fluent 파랑) | `#0F6CBD` | 같은 색상 25% 밝게 혼합 |

강조색 후보: 파랑 `#0F6CBD`, 남색 `#5B5FC7`, 청록 `#0E7C7B`, 초록(Excel) `#107C41`, 자주 `#B146C2`. 설정 → 모양에서 선택.

### 상태색 (shared 팔레트)
| 상태 | 글자 | 배지 배경(라이트) |
|---|---|---|
| 대기 | `#616166` | `#EDEDF0` |
| 변환 중 | 강조색 | 강조색 12% |
| 완료 | `#107C10` | `#DFF6DD` |
| 표 없음/경고 | `#9D5D00` | `#FFF4CE` |
| 실패 | `#C50F1F` | `#FDE7E9` |
| 취소/건너뜀 | `#8E8E95` | `#EDEDF0` |
다크 모드는 글자색을 밝게, 배경은 글자색 18% 알파로 만든다.

### 타이포
- 글꼴: `맑은 고딕`(없으면 `Segoe UI`). 본문 13px, 보조 12px, 카드 제목 15px 굵게, 요약 숫자 22px 굵게, 창/다이얼로그 제목 18px 굵게.
- 글자 크기 배율(90~140%)은 설정에 저장하고 모든 크기를 배율로 곱한다. DPI 스케일은 FlatLaf `UIScale` 이 처리.

### 간격/모양
- 4px 기반(주로 8의 배수) 간격. 화면 바깥 여백 12~16px, 카드 안쪽 여백 16px, 카드 사이 12px.
- 카드: 흰 면 + 1px 테두리 + 반경 8px(그림자 없음 → 가볍고 빠름). 버튼/입력 반경 8px, 배지는 완전 둥근 알약형.
- 표 행 높이 약 48px(2줄: 파일명 + 폴더 경로), 호버 행 연한 회색, 선택 행은 강조색 14% 알파 + 좌측 강조 막대.
- 스크롤바 12px 얇은 알약형, 버튼 없음.

### 컴포넌트 규칙
- 주 행동(변환 시작, 저장)은 강조색 채움 버튼 1개만. 나머지는 윤곽선/투명(툴바) 버튼.
- 툴바: 아이콘 + 짧은 글자, 그룹 사이 세로 구분선. 위험한 동작(전체 비우기)은 메뉴/우클릭에만 둔다.
- 상태는 항상 색 + 글자(색약 대응)로 표시. 아이콘은 SVG(Lucide 스타일 선 아이콘, 24px 그리드, 2px 선)를 코드에 포함하고 테마색으로 재채색.
- 빈 상태: 점선 드롭존 + 아이콘 + 한 줄 설명 + 주 버튼(파일 추가) + 보조 버튼(폴더 추가).
- 알림: 창 안 토스트(우하단, 4초), 창이 비활성일 때는 시스템 트레이 알림.
- 오류 문구는 사용자 언어로 짧게, 전문/스택트레이스는 상세 패널과 로그에.

## 3. 엔진에 요청할 사항
- `ConvertJob.warnings` 를 채울 때 문장은 사용자가 이해할 수 있는 한국어 한 줄로(예: `글상자 2개는 변환하지 못했습니다`). UI 는 목록으로 그대로 보여 주고 개수를 배지로 표시한다.
- 가능하면 `HwpTableExtractor.extract` 가 `Thread.interrupted()` 를 가끔 확인해 취소를 빠르게 처리(현재는 파일 하나 단위로만 안전 종료).
- HWPX 지원 예정이 있다면 확장자 판별 한 곳(`service` 쪽 `FileKinds`)만 바꾸면 UI 가 따라온다.
