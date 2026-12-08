# 01. 계획

## 1. 목표
HWP(5.x 바이너리) 문서 안의 표를 모두 추출해 **파일당 xlsx 1개, 표마다 시트 1개**로 저장하는
Windows GUI 프로그램을 만들고 **exe로 배포**한다. 사용자는 exe만 실행하면 된다(별도 설치 불필요).

## 2. 확정된 요구사항 (사용자 답변)
| 항목 | 결정 |
|---|---|
| 출력 단위 | 입력 hwp 1개 → xlsx 1개, 문서 내 표 1개 → 시트 1개 |
| UI | GUI. 파일 선택, 파일 목록, 파일별 상태(대기/변환중/완료/실패), 설정(출력 폴더 등) |
| 산출물 양식 | `data/*.xlsx` 샘플을 분석해 기본 양식 규격화 → [02-excel-format.md](02-excel-format.md) |
| 배포 | exe + 부속 폴더 가능. 사용자 측 추가 패키지(JDK/Python 등) 설치 없어야 함 |
| 언어 | 자유(구현자 판단) → **Java 단일** |
| 문서화 | docs/ 에 계획·기능별 구현·체크리스트를 md로 유지 (이어받기 가능하도록) |

## 3. 기술 스택 결정
- **언어: Java 17 단일.** 이유: HWP 파서(hwplib)가 Java라 Python 혼용 시 exe에 JRE+Python을 둘 다 넣어야 함.
- **HWP 읽기: [hwplib](https://github.com/neolord0/hwplib)** — HWP 5.x를 객체 모델로 읽는다
  (표/행/셀/병합 정보를 직접 제공). **hwpx 변환 단계는 두지 않는다.**
  - 대안(폴백): 같은 작성자의 [hwp2hwpx](https://github.com/neolord0/hwp2hwpx)로 hwpx 생성 후 XML(`hp:tbl/tr/tc`) 파싱.
    hwplib으로 병합셀/중첩표 추출에 문제가 있을 때만 검토.
- **Excel 쓰기: Apache POI (poi-ooxml)** — 병합, 스타일, 인쇄 설정 지원.
- **GUI: Swing (+ FlatLaf 룩앤필).** 별도 런타임(JavaFX 모듈) 불필요, 의존성 단순.
- **빌드: Gradle(wrapper)** + shadow(fat jar). 
- **exe 패키징: `jpackage --type app-image`** → JRE 포함 `table_extract/table_extract.exe` 폴더 배포.
  (필요 시 Inno Setup/zip으로 묶음.)
- **개발 환경 준비물:** JDK 17+ (jpackage 포함). 현재 PC에는 Java/Python 없음 → `winget install EclipseAdoptium.Temurin.17.JDK`.
  (Gradle은 wrapper로 자동 다운로드)

## 4. 아키텍처
```
table_extract/
├─ docs/                      이 문서들
├─ data/                      샘플(읽기 전용)
├─ src/main/java/.../
│  ├─ model/    Table, Cell, ConvertJob, JobStatus
│  ├─ hwp/      HwpTableExtractor   (hwplib → Table 목록)
│  ├─ excel/    XlsxWriter, ExcelStyleSpec  (Table 목록 → xlsx)
│  ├─ service/  ConvertService (작업 큐, 백그라운드 실행, 진행 이벤트)
│  ├─ config/   Settings (JSON/properties 저장)
│  └─ ui/       MainFrame, FileTableModel, SettingsDialog
├─ build.gradle / settings.gradle
└─ scripts/build-exe.ps1      fat jar → jpackage
```
데이터 흐름: `File(.hwp)` → `HwpTableExtractor` → `List<Table>` → `XlsxWriter` → `출력폴더/원본명.xlsx`.
UI와 변환 로직은 `ConvertService` 이벤트(리스너)로만 연결해 CLI/테스트에서도 재사용 가능하게 한다.

## 5. 마일스톤
| M | 내용 | 기능 문서 |
|---|---|---|
| M0 | 개발환경 구성(JDK, Gradle 프로젝트 골격) | [F00](features/F00-setup.md) |
| M1 | 기준 HWP 1개에서 표 추출(탐색 + 추출기) | [F01](features/F01-hwp-extract.md) |
| M2 | xlsx 출력(양식 적용) | [F02](features/F02-xlsx-writer.md) |
| M3 | 변환 서비스(큐/상태/오류처리) | [F03](features/F03-convert-service.md) |
| M4 | GUI(목록/상태/설정) | [F04](features/F04-gui.md) |
| M5 | 전체 data/*.hwp 일괄 검증 및 보정 | [F05](features/F05-batch-validation.md) |
| M6 | exe 패키징 및 클린 PC 실행 검증 | [F06](features/F06-packaging.md) |

M1이 가장 위험하다(병합/중첩 표 처리). M1 결과로 02 양식·F02 설계를 확정한다.

## 6. 리스크
- hwplib이 못 읽는 파일(HWP 3.0, 배포용/암호 문서, 손상 파일) → 실패 상태로 표시하고 계속 진행.
- 중첩 표: 시트 분리 vs 셀 내 텍스트 병합 정책을 M1에서 결정.
- 한글 셀 텍스트의 개체(그림, 수식, 글상자) → 텍스트만 추출, 그림은 v1 범위 외.
- HWP 셀 크기(HWPUNIT) → Excel 열너비/행높이 환산 오차.
- jpackage exe는 JRE 포함으로 크기 ~50MB.

## 7. 범위 외 (v1)
hwpx/doc 입력, 그림/도형 추출, 표 밖 본문 텍스트 추출, 셀 서식(글꼴/색) 완전 재현, 설치 프로그램.

## 8. 결정 로그
- (2026-12-07) hwpx 경유 대신 hwplib 직접 읽기 + Java 단일 스택 채택. GUI는 Swing.
- (2026-12-07) 사용자 확정: xlsx 샘플은 스타일 참고용. 시트명=표 앞 문단 제목(없으면 `표N`). 표 없는 문서는 xlsx 미생성+"표 없음". 우선 테스트 대상은 `data/T-0711-00-0x*.hwp` 문서들만.
- (2026-12-07) .venv/uv는 Python 도구라 미사용. Java는 Gradle wrapper(빌드 고정) + jpackage(JRE 번들)로 동일 목적 달성.
- (2026-12-07) 사용자 요청: 표 단위가 아니라 **페이지 단위**로 시트 생성(같은 페이지의 세로로 이어진 표는 한 시트). 페이지는 표 높이 누적으로 추정. 시트명 번호 = 페이지 번호.
