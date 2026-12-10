# hwp-table-extract

HWP(한글 5.x) 문서의 표를 Excel(xlsx)로 변환하는 Windows 프로그램입니다.

- HWP 파일 1개 → xlsx 1개, 쪽(표) 묶음마다 시트 1개
- 테두리·글꼴·크기·색·병합 셀·그림(로고)·꼬리말 등 원본 서식을 최대한 그대로 재현
- 여러 파일 일괄 변환, 폴더 추가, 드래그 앤 드롭, 프리셋, 이력, 변환 리포트
- 기본 출력 폴더: 다운로드

## 사용법
1. [Releases](https://github.com/z0104241/hwp-table-extract/releases) 에서 최신 `table_extract_vX.Y.Z.zip` 을 받아 원하는 폴더에 풉니다. (Java 설치 불필요 — JRE 포함)
2. `table_extract\table_extract.exe` 를 실행하고 HWP 파일/폴더를 끌어다 놓습니다.
3. 변환을 시작하면 xlsx 가 출력 폴더에 만들어집니다.

명령줄: `table_extract.exe --cli <출력폴더> <hwp 파일들...>`

## 알려진 한계
- 글상자·도형 안의 글자, EMF/WMF 그림은 반영되지 않을 수 있습니다(변환 시 경고 표시).
- HWPX 는 지원하지 않습니다. HWP 5.x 만 지원합니다.

## 개발
- Java 17, Gradle, Swing(FlatLaf), hwplib, Apache POI, jpackage
- 테스트: `./gradlew test`  /  exe 빌드: `powershell -File scripts/build-exe.ps1`
- 설계·진행 문서: [docs/README.md](docs/README.md)
