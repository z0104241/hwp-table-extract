# hwp-table-extract

HWP(한글 5.x) 문서의 표를 Excel(xlsx)로 변환하는 Windows 프로그램.

[![다운로드](https://img.shields.io/badge/%EB%8B%A4%EC%9A%B4%EB%A1%9C%EB%93%9C-Windows%20zip-2563eb?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/z0104241/hwp-table-extract/releases/latest/download/table_extract.zip)

위 버튼을 누르면 `table_extract.zip`(약 67MB)이 바로 내려받아집니다. 설치 방법은 [아래](#설치)에 있습니다.

![메인 화면](docs/images/main-light.png)

HWP 파일 하나가 xlsx 파일 하나가 되고, 쪽마다 시트가 하나씩 생깁니다. 테두리, 글꼴, 병합 셀, 로고 같은 서식은 가능한 한 원본과 같게 옮깁니다. 한글이 설치되어 있지 않아도 동작하고, 문서는 이 PC 밖으로 나가지 않습니다.

## 설치

1. 위의 **다운로드** 버튼을 눌러 `table_extract.zip`을 받습니다.
2. 받은 파일을 오른쪽 클릭 → **모두 압축 풀기**를 누르고, 원하는 위치(예: 바탕화면, 문서 폴더)에 풉니다.
3. 풀린 `table_extract` 폴더 안의 `table_extract.exe`를 더블클릭합니다.

Java 같은 다른 프로그램은 설치하지 않아도 됩니다. 압축을 풀지 않고 zip 안에서 바로 실행하면 동작하지 않으니 꼭 풀어서 실행하세요. 폴더째 옮기거나 바로가기를 만들어 써도 됩니다.

처음 실행할 때 "Windows의 PC 보호" 창이 뜨면 **추가 정보 → 실행**을 누르세요. 이 프로그램에 코드 서명이 없어서 나오는 경고입니다.

새 버전은 프로그램을 켤 때 알려 주고, 안내 창에서 누르면 자동으로 바뀝니다. 직접 받고 싶으면 [Releases](https://github.com/z0104241/hwp-table-extract/releases) 페이지에서 지난 버전도 볼 수 있습니다.

## 사용법

1. HWP 파일이나 폴더를 창에 끌어다 놓거나 `파일 추가` / `폴더 추가`를 누릅니다.
2. `변환 시작`(F5)을 누릅니다.
3. xlsx가 출력 폴더에 만들어집니다. 기본값은 다운로드 폴더이고, 설정에서 바꿀 수 있습니다.

그 밖에 쓸 수 있는 기능:

- 변환 옵션 프리셋(원본 서식 그대로 / 단순 표 / 직접 만든 것), 파일명 템플릿, 같은 이름이 있을 때의 처리(번호 붙이기, 덮어쓰기, 건너뛰기)
- 일시정지, 중지, 실패한 항목만 다시 시도
- 변환 이력, 경고 표시, 리포트 내보내기(HTML/CSV)
- 라이트/다크 테마
- 시작할 때 새 버전 확인과 업데이트. 설정 → 고급에서 끌 수 있습니다. 확인할 때는 릴리스 번호만 조회합니다.

| 단축키 | 동작 |
|---|---|
| Ctrl+O / Ctrl+Shift+O | 파일 / 폴더 추가 |
| F5 | 변환 시작 |
| Ctrl+P | 일시정지 / 계속 |
| Esc | 중지 |
| Ctrl+E | 결과 폴더 열기 |
| Ctrl+F | 목록 검색 |
| Ctrl+, | 설정 |

화면 없이 변환만 할 때:

```
table_extract.exe --cli <출력폴더> <파일1.hwp> <파일2.hwp> ...
```

## 변환 결과

- 같은 쪽에서 세로로 이어진 표는 한 시트로 합칩니다. 시트 이름은 표 앞 문단 → 첫 칸 글자 → `표N` 순으로 정합니다.
- 표 밖의 제목과 안내문은 시트에 포함하고, 쪽 아래 꼬리말(로고·문서코드)은 모든 시트에 넣습니다. 둘 다 설정에서 끌 수 있습니다.
- 인쇄 영역과 쪽 나누기 미리보기가 설정되어 있어서 내용 밖은 회색으로 보입니다. 행과 열은 숨기지 않습니다.

![다크 테마](docs/images/main-dark.png)

## 한계

- HWP 5.x만 지원합니다. `.hwpx`는 읽지 못합니다.
- 글상자와 도형 안의 글자는 가져오지 못합니다. 해당 문서에는 변환 경고가 표시됩니다.
- EMF/WMF 그림은 넣지 못합니다. PNG, JPG, BMP는 됩니다.
- 굵은 바깥 테두리가 원본보다 얇게 보이는 경우가 있고, 빈 문단으로 띄운 세로 간격은 재현하지 않습니다.
- 암호가 걸린 문서, 다단 편집이나 각주가 많은 문서는 충분히 확인하지 못했습니다.

이상하게 변환되는 문서는 [Issues](https://github.com/z0104241/hwp-table-extract/issues)로 알려 주세요. 개인정보가 있는 문서는 그 부분을 지운 사본이나 화면 캡처로 부탁드립니다.

## 동작 방식

[hwplib](https://github.com/neolord0/hwplib)으로 HWP를 읽어 표, 문단, 그림을 모델로 만든 뒤 [Apache POI](https://poi.apache.org/)로 xlsx를 씁니다.

- 쪽 나눔은 HWP 줄 배치 정보(LineSeg)의 세로 위치가 새 쪽에서 되돌아가는 지점으로 계산합니다.
- 서로 맞닿은 셀의 테두리가 다르면 굵은 쪽을 택해 Excel 규칙에 맞게 합칩니다.
- 변환 품질은 원본 미리보기와 결과를 나란히 그려 비교하며 맞춥니다. ([docs/features/F07-fidelity-loop.md](docs/features/F07-fidelity-loop.md))

## 빌드

Java 17, Gradle. UI는 Swing + [FlatLaf](https://www.formdev.com/flatlaf/)입니다.

```powershell
git clone https://github.com/z0104241/hwp-table-extract.git
cd hwp-table-extract
.\gradlew.bat shadowJar                    # build\libs\table_extract-x.y.z.jar
powershell -File scripts\build-exe.ps1     # dist\table_extract\table_extract.exe (JRE 포함)
```

설계와 진행 기록은 [docs/](docs/README.md)에 있습니다. 릴리스를 올리는 방법은 [docs/features/F08-auto-update.md](docs/features/F08-auto-update.md)를 보세요.

## 라이선스

아직 정하지 않았습니다. 사용한 오픈소스(hwplib, Apache POI, FlatLaf 등)의 목록은 프로그램의 도움말 → 정보에서 볼 수 있습니다.
