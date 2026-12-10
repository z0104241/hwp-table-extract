<div align="center">

<img src="packaging/app-128.png" width="96" alt="logo">

# hwp-table-extract

**한글(HWP) 문서 속 표를 Excel(xlsx)로 — 서식 그대로, 여러 파일을 한 번에.**

![version](https://img.shields.io/badge/version-0.3.0-2563eb)
![platform](https://img.shields.io/badge/platform-Windows%2010%2F11-0078d4)
![java](https://img.shields.io/badge/Java-17-orange)
![local](https://img.shields.io/badge/documents-processed%20locally-16a34a)

[다운로드](https://github.com/z0104241/hwp-table-extract/releases/latest) ·
[사용법](#사용법) ·
[알려진 한계](#알려진-한계) ·
[개발 문서](docs/README.md)

<img src="docs/images/main-light.png" width="820" alt="메인 화면">

</div>

---

## 왜 만들었나
양식 문서(작업허가서, 점검표, 교육일지…)는 대부분 HWP 표로 되어 있습니다. 이것을 Excel로 옮겨 쓰려면 복사·붙여넣기 후 테두리, 글자 크기, 병합 셀, 로고를 다시 손봐야 합니다.
**hwp-table-extract** 는 HWP 파일을 읽어 표와 서식을 그대로 xlsx 로 만들어 줍니다. 한글 프로그램이 설치되어 있지 않아도 됩니다.

## 주요 기능
| | |
|---|---|
| 📑 **서식 재현** | 테두리(종류·굵기·색), 글꼴·크기·굵기·색, 한 칸 안의 글자 서식 혼합, 배경색, 문단 정렬·들여쓰기, 병합 셀 |
| 🖼️ **그림·꼬리말** | 표 안 로고/사진, 쪽 아래 꼬리말(로고·문서코드·규격)을 모든 시트에 |
| 📄 **쪽 나눔 유지** | 원본 쪽 구분 그대로 시트를 나누고, 같은 쪽의 세로로 이어진 표는 한 시트로 합침 |
| 🗂️ **일괄 변환** | 파일·폴더 추가, 드래그 앤 드롭, 하위 폴더 포함, 동시 처리, 일시정지/중지/실패 항목 재시도 |
| ⚙️ **프리셋** | "원본 서식 그대로", "단순 표", 직접 만든 프리셋. 파일명 템플릿, 충돌 정책(번호/덮어쓰기/건너뛰기) |
| 🧾 **이력·리포트** | 변환 이력, 경고 배지, HTML/CSV 리포트 내보내기, 진단 정보 복사 |
| 🎨 **엔터프라이즈 UI** | 라이트/다크/자동 테마, 상세 패널, 단축키, 트레이 알림 |
| 🔄 **자동 업데이트** | 켤 때 새 버전을 확인하고, 동의하면 내려받아 교체 후 재시작 (설정에서 끌 수 있음) |
| 🔒 **개인 정보 보호** | 문서 처리는 모두 내 PC 안에서. 문서를 외부로 보내지 않습니다 (업데이트 확인 때 릴리스 번호만 조회) |

<div align="center">
<img src="docs/images/main-dark.png" width="820" alt="다크 테마">
</div>

## 사용법
1. [**Releases**](https://github.com/z0104241/hwp-table-extract/releases/latest) 에서 `table_extract_vX.Y.Z.zip` 을 받아 원하는 폴더에 풉니다. (Java 설치 불필요 — JRE 포함)
2. `table_extract\table_extract.exe` 를 실행합니다.
3. HWP 파일이나 폴더를 창에 끌어다 놓거나 **파일 추가 / 폴더 추가** 를 누릅니다.
4. **변환 시작(F5)**. 결과 xlsx 는 기본적으로 **다운로드** 폴더에 저장됩니다. (설정에서 변경 가능)

> 설치 프로그램이 아니라 압축을 푸는 방식입니다. Program Files 같은 쓰기 제한 폴더보다 사용자 폴더에 푸는 것을 권장합니다.

새 버전이 나오면 프로그램을 켤 때 알려 줍니다. **지금 업데이트**를 누르면 자동으로 내려받아 교체하고 다시 시작합니다. (꺼 두려면 설정 → 고급)

### 결과 파일 규칙
- HWP 1개 → xlsx 1개
- 쪽(표) 묶음마다 시트 1개. 시트 이름은 표 앞 문단 제목 → 첫 칸 글자 → `표N` 순으로 정합니다.
- 모든 시트에 인쇄 영역과 "쪽 나누기 미리보기"가 설정되어 내용 밖은 회색으로 보입니다.

### 단축키
| | |
|---|---|
| `Ctrl+O` / `Ctrl+Shift+O` | 파일 / 폴더 추가 |
| `F5` | 변환 시작 |
| `Ctrl+P` | 일시정지 / 계속 |
| `Esc` | 중지 |
| `Ctrl+E` | 결과 폴더 열기 |
| `Ctrl+F` | 목록 검색 |
| `Ctrl+,` | 설정 |
| `F1` | 도움말 |

### 명령줄
```
table_extract.exe --cli <출력폴더> <파일1.hwp> <파일2.hwp> ...
```
화면 없이 변환만 수행하고 파일마다 결과 한 줄을 출력합니다.

## 알려진 한계
- **HWP 5.x 만 지원**합니다. HWPX(`.hwpx`)는 지원하지 않습니다.
- 글상자·도형 안의 글자는 가져오지 못합니다. 해당 문서에는 변환 경고가 표시됩니다.
- EMF/WMF 형식의 그림은 넣지 못합니다. (PNG/JPG/BMP 등은 지원)
- 일부 굵은 바깥 테두리가 원본보다 얇게 보일 수 있고, 빈 문단으로 띄운 세로 간격은 재현하지 않습니다.
- 암호가 걸린 문서, 다단 편집·각주가 많은 문서는 검증이 충분하지 않습니다.

변환 결과가 어색한 문서를 [Issues](https://github.com/z0104241/hwp-table-extract/issues) 로 알려 주시면 개선에 큰 도움이 됩니다.
(문서에 개인정보가 있으면 지운 사본이나 화면 캡처로 알려 주세요.)

## 동작 원리
```
 .hwp ──hwplib──▶ 표/문단/그림 모델 ──Apache POI──▶ .xlsx
        (읽기)     (쪽 나눔 계산, 중첩 표 펼치기,    (셀 서식·테두리 충돌 해결,
                    본문 문단, 꼬리말 추출)           그림 배치, 인쇄 설정)
```
- 쪽 나눔은 HWP 줄 배치 정보(LineSeg)의 세로 위치가 새 쪽에서 되돌아가는 것을 이용해 정확히 계산합니다.
- 인접한 셀의 서로 다른 테두리는 Excel 규칙에 맞게 굵은 쪽을 택해 합칩니다.
- 개발 중에는 원본 미리보기와 변환 결과를 나란히 그려 비교하는 도구로 서식 오차를 줄여 갑니다. ([충실도 루프](docs/features/F07-fidelity-loop.md))

## 개발
- Java 17 · Gradle · Swing + [FlatLaf](https://www.formdev.com/flatlaf/) · [hwplib](https://github.com/neolord0/hwplib) · [Apache POI](https://poi.apache.org/) · jpackage
```powershell
git clone https://github.com/z0104241/hwp-table-extract.git
cd hwp-table-extract
.\gradlew.bat shadowJar                    # build\libs\table_extract-x.y.z.jar
java -jar build\libs\table_extract-0.3.0.jar
powershell -File scripts\build-exe.ps1     # dist\table_extract\table_extract.exe (JRE 포함)
```
설계·진행 기록은 [docs/](docs/README.md) 에 있습니다. (아키텍처, xlsx 양식 규격, 기능별 설계 문서)

## 라이선스
라이선스는 아직 지정되지 않았습니다. 사용·배포 조건은 저장소 소유자가 정합니다.
사용한 오픈소스(hwplib, Apache POI, FlatLaf 등)의 목록과 라이선스는 프로그램의 **도움말 → 정보** 에서 볼 수 있습니다.
