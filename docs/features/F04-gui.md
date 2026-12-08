# F04. GUI (Swing + FlatLaf)

상태: 2026-12-08 전면 리디자인 구현 완료 (브랜치 `ui-redesign`). 화면은 `--screenshot` 렌더링으로 라이트/다크 모두 눈으로 확인했고,
실제 변환(샘플 37개, 약 5초)과 5000개 항목 갱신(EDT 지연 최대 11ms)도 확인했다. 사용자의 실제 마우스 조작 테스트(드래그 앤 드롭, 우클릭 메뉴, 트레이 알림)는 확인 필요.
디자인 근거(팔레트·타이포·간격·참고 URL)는 [F04-ui-design.md](F04-ui-design.md).

## 화면 구성
```
┌ 제목 줄(메뉴 내장: 파일/편집/보기/도구/도움말) ─────────────────────────────┐
│ 도구 모음: 파일 추가 폴더 추가 | 변환 시작 일시정지 중지 | 결과 폴더 설정    프리셋▼ 테마 도움말 │
│ 탭: [변환 큐] [이력] [로그]                                                 │
│ ┌ 변환 큐(검색) ───────────────────────┐ ┌ 상세 정보 ─────────────┐  │
│ │ 빈 상태: 점선 드롭존 + 파일/폴더 추가   │ │ 경로, 시트·그림·시간·크기  │  │
│ │ 표: 파일/상태 칩/시트/그림/시간/크기/비고│ │ 경고 목록, 오류 전문       │  │
│ └──────────────────────────────────────┘ └──────────────────────────┘  │
│ 요약 카드(전체/대기/완료/표 없음/실패 — 클릭하면 필터) / 진행바 + 시작·일시정지·중지 │
│ 상태줄: 출력 폴더(클릭 시 열기)                        동시 처리 · 프리셋 │
└────────────────────────────────────────────────────────────────────┘
```
토스트(우상단), 드래그 중 전체 창 드롭 안내 막, 트레이 알림(창이 가려졌을 때)이 겹쳐 뜬다.

## 소스 구조 (`src/main/java/kr/tableextract/`)
| 경로 | 내용 |
|---|---|
| `Main.java` | 진입점. `--cli <출력폴더> <hwp...>` 유지, 일반 인자는 큐에 추가, 개발용 `--gen-icons <폴더>`, `--screenshot <폴더>` |
| `config/Settings.java` | 설정(기존 키 호환 + 새 키), `appDir()`(시스템 속성 `table_extract.home` 으로 변경 가능) |
| `config/Presets.java` | 변환 옵션 프리셋(기본 4종 + 사용자 정의 `presets.properties`) |
| `service/ConvertService.java` | 변환 실행기: 일시정지/재개/취소/실행 중 추가, `.part` 임시 파일 후 이름 변경, 출력 경로 규칙(구조 유지·템플릿·충돌 정책) |
| `service/History.java` `AppLog.java` `Reports.java` `FileKinds.java` `AppInfo.java` | 이력(tsv), 로그, CSV/HTML 리포트, 폴더 탐색(.hwp/.hwpx 분류), 버전 정보 |
| `ui/MainFrame.java` | 메뉴·도구 모음·탭·하단 요약/진행·상태줄·단축키·드래그 앤 드롭·변환 제어·알림 |
| `ui/QueuePanel.java` `QueueModel.java` | 큐 테이블(정렬/필터/열 표시/호버/칩 렌더러), 갱신 알림 모아 보내기 |
| `ui/DetailPanel.java` `HistoryPanel.java` `LogPanel.java` | 상세 패널, 이력 탭, 로그 탭 |
| `ui/dialogs/` | `SettingsDialog`(사이드바 6분류) `HelpDialog` `AboutDialog` `OnboardingDialog` |
| `ui/components/` | `Card` `Chip` `StatCard` `DropZone` `Toasts` `Bar` `RLabel` `WrapText` `VPanel` `Ui` |
| `ui/theme/` | `Theme`(팔레트·FlatLaf 적용) `Icons`(SVG) `AppIcon`(Java2D 로고, PNG/ICO 생성) |
| `ui/dev/UiShots.java` | 개발용 화면 캡처(가짜 데이터/실제 변환/5000개 성능) |
| `resources/icons/*.svg` | 선 아이콘(Lucide 스타일, 24px) / `resources/app.properties`(빌드 때 버전·날짜 치환) |
| `packaging/` | `app.ico`, `app-*.png` (jpackage `--icon`) |

## 기능 목록
- **큐 관리**: 파일/폴더 추가(끌어놓기는 항상 동작, 변환 중에도 가능), 중복 자동 무시, 폴더는 하위 폴더 포함 옵션(설정/보기 메뉴/폴더 선택창),
  `.hwp` 만 처리하고 `.hwpx` 는 개수와 함께 ‘지원하지 않음’ 안내, 선택 제거(Delete), 완료 항목 제거, 큐 비우기(확인), 실패 항목 재시도, 선택 항목만 변환,
  파일명 검색(Ctrl+F)과 상태 필터(요약 카드 클릭).
- **실행 제어**: 시작(F5/Ctrl+Enter), 일시정지/계속(Ctrl+P), 중지(Esc, 진행 중인 파일은 마무리하고 나머지는 ‘취소’), 실행 중 추가, 창 닫을 때 확인.
- **결과 열기**: 더블클릭/Enter = xlsx 열기, 폴더에서 보기(`explorer /select,`), 경로 복사, 원본 열기, 우클릭 메뉴, 상세 패널 버튼.
- **큐 표**: 상태 칩(대기·변환 중(회전 표시)·완료·표 없음·실패·취소·건너뜀), 시트/그림/소요/크기, 비고(경고 배지 + 내용), 열 정렬·크기 조절·표시 선택(헤더 우클릭/보기 메뉴), 다중 선택, 호버.
- **상세 패널**: 원본/결과 경로(열기·폴더·복사), 요약 4칸, `ConvertJob.warnings` 목록(비어 있으면 ‘경고 없음’), 오류 요약 + 기술 정보(스택 트레이스)·전문 복사. 다중 선택 시 상태별 개수·합계.
- **설정**(사이드바): ① 출력(다운로드/원본과 같은 폴더/지정 폴더, 하위 폴더 구조 유지, 충돌 정책 번호/덮어쓰기/건너뛰기, 파일명 템플릿 `{이름}{날짜}{시각}` 미리보기, 폴더 추가 시 하위 폴더 포함)
  ② 변환 옵션(XlsxOptions 7개 + 프리셋 저장/삭제) ③ 성능(동시 처리 1~8) ④ 모양(라이트/다크/시스템, 강조색 5종, 글자 크기 90~140%) ⑤ 알림(완료 알림/소리/결과 폴더 자동 열기)
  ⑥ 고급(로그·설정 폴더 열기, 설정 내보내기/가져오기/초기화, 이력 삭제, 시작 안내 다시 보기). 저장해야 반영.
- **프리셋**: 도구 모음 목록/도구 메뉴에서 즉시 전환(다음 변환부터). 기본 “원본 서식 그대로 / 단순 표(서식 없음) / 표마다 시트 분리 / 그림 제외”.
- **이력/로그**: `%APPDATA%\table_extract\history.tsv`(최근 5000건), 이력 탭(상태·검색·CSV 내보내기·열기), 로그 탭(복사/저장/지우기/로그 폴더, 경고·오류만 보기),
  `파일 → 변환 리포트 내보내기(HTML/CSV)`. 로그는 `logs\app-날짜.log`(14일 보관).
- **알림**: 완료 토스트 + 트레이 알림(창이 비활성일 때) + 완료음 옵션 + 결과 폴더 자동 열기 옵션.
- **사용성**: 창 위치/크기/최대화·분할 위치·열 너비/표시·최근 폴더·마지막 폴더 기억, 툴팁, 메뉴 니모닉(Alt+F/E/V/T/H), DPI 스케일(FlatLaf), 글자 크기 단축키.
- **도움말/정보**: 첫 실행 안내 2장, 도움말 4절(시작하기/지원 범위와 한계/단축키/문제 해결), 정보(버전·빌드·라이선스 표·진단 정보 복사), `도움말 → 진단 정보 복사`.
- **명령줄**: `table_extract.exe <hwp 또는 폴더...>` 는 큐에 추가. `--cli <출력폴더> <hwp...>` 기존 동작 유지.
- **앱 아이콘**: `AppIcon`(Java2D)으로 창 아이콘/트레이 아이콘/PNG/ICO 생성 → exe 아이콘(`packaging\app.ico`).

## 단축키
| 키 | 동작 | 키 | 동작 |
|---|---|---|---|
| Ctrl+O | 파일 추가 | Ctrl+Shift+O | 폴더 추가 |
| F5, Ctrl+Enter | 변환 시작 | Ctrl+Shift+Enter | 선택 항목만 변환 |
| Ctrl+P | 일시정지/계속 | Esc | 중지 |
| Delete | 선택 제거 | Ctrl+A | 전체 선택 |
| Ctrl+F | 검색 | Enter | 결과 열기 |
| Ctrl+E | 결과 폴더 | Ctrl+, | 설정 |
| Ctrl+1/2/3 | 탭 전환 | Ctrl++ / Ctrl+- / Ctrl+0 | 글자 크기 |
| F1 | 도움말 | Alt+F4 | 끝내기 |

## 설정 키 (`%APPDATA%\table_extract\settings.properties`)
기존: `outputSameAsSource outputDir conflict(NUMBER|OVERWRITE|SKIP) threads opt.*`
신규: `keepStructure nameTemplate includeSubfolders theme(LIGHT|DARK|AUTO) accent fontScale notifyDone notifySound openFolderWhenDone onboardingDone activePreset lastDir recentDirs`
`win.x win.y win.w win.h win.max split showDetail cols.hidden cols.width`. 없는 키는 기본값이므로 이전 설정 파일을 그대로 읽는다.
다른 파일: `presets.properties`, `history.tsv`, `logs\`. 테스트/캡처용으로 `-Dtable_extract.home=<폴더>` 로 위치를 바꿀 수 있다.

## 개발용 명령
```
java -jar build\libs\table_extract-<버전>.jar --screenshot tmp\shots            # 가짜 데이터로 라이트/다크 화면 PNG
java -Dshots.data=<hwp폴더> -jar ... --screenshot tmp\shots                      # 실제 변환 흐름까지 캡처
java -Dshots.perf=1 -jar ... --screenshot tmp\shots                             # 5000개 갱신 성능
java -jar ... --gen-icons packaging                                              # 아이콘 PNG/ICO 재생성
```

## 설계 결정
- 렌더링: 표 셀은 `JTable` 렌더러 대신 컴포넌트 하나가 직접 그린다(칩·경고 배지·2줄 파일 셀). 행 갱신은 작업 스레드에서 `touch` 만 하고 100ms 타이머가 모아서 알린다.
- 정렬은 `TableRowSorter`(갱신 시 재정렬은 필터가 있을 때만) → 변환 중 행이 튀지 않는다.
- 경로 글꼴: 맑은 고딕은 `\` 가 `₩` 로 보이므로 경로 텍스트는 `Dialog` 글꼴(한글은 자동 대체)을 쓴다.
- 창 장식: FlatLaf 네이티브 창 장식(제목 줄에 메뉴 내장, 다크 모드에서 제목 줄도 다크).
- 토스트는 우상단(하단은 진행 제어 버튼을 가린다).
- `Settings.Conflict.SKIP`, `JobStatus.SKIPPED`, `ConvertJob.baseDir/detail/startedAt/finishedAt/isFinished()` 를 추가했다(기존 필드는 그대로).

## 알려진 한계 / 다음 할 일
- 변환 중 파일 하나는 중간에 끊을 수 없다(엔진에 인터럽트 확인이 없음). 중지/종료는 파일 단위.
- 일시정지는 ‘다음 파일 시작 전’에 멈춘다(진행 중인 파일은 끝까지).
- 트레이 알림은 SystemTray 지원 환경에서만, 창이 활성이 아닐 때만 나온다. 완료음은 Windows 기본 알림음.
- 원본 열기는 PC 에 한글이 설치되어 있어야 한다(연결 프로그램 사용).
- 드래그 앤 드롭·우클릭 메뉴·트레이 알림은 캡처로 확인할 수 없어 사용자 확인이 필요하다.
- 접근성(스크린 리더), 다국어는 미지원(UI 문구는 한국어 고정).

## 체크리스트
- [x] 디자인 리서치/토큰 정리 (F04-ui-design.md)
- [x] 테마(라이트/다크/시스템, 강조색, 글자 배율) + 아이콘
- [x] 메인 창(메뉴/도구 모음/큐/상세/요약/진행/상태줄)
- [x] 큐 관리·실행 제어·결과 열기·우클릭 메뉴
- [x] 설정 개편 + 프리셋
- [x] 이력/로그/리포트
- [x] 도움말/정보/첫 실행 안내/진단 정보
- [x] 창 상태 기억, 단축키
- [x] 앱 아이콘/exe 메타데이터(`--icon --app-version --description --vendor`)
- [x] 단위 테스트(서비스 제어·출력 경로·설정·프리셋·이력·리포트)
- [ ] 사용자 수동 확인(드래그 앤 드롭, 트레이, 다중 모니터/DPI)
