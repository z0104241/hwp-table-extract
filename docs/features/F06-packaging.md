# F06. exe 패키징

상태: 부분 완료 — exe 생성·기동 확인, 클린 PC 검증 미실시

## 목표
JRE 포함 exe를 만들고, Java가 없는 PC에서 실행되는지 검증한다.

## 설계
- `scripts/build-exe.ps1`: `gradlew shadowJar` → `jpackage --type app-image --name table_extract --input build/libs --main-jar ... --win-console 없음 --icon`
- 산출: `dist/table_extract/table_extract.exe` (+ runtime, app 폴더). zip으로 배포.
- JRE 축소 필요 시 jlink 모듈 지정(`java.desktop`, `java.logging`, `java.xml` 등).
- 클린 환경 검증(Java/Python 없는 PC 또는 Windows Sandbox).

## 구현 기록 (작업 후 갱신)
- 변경 파일: (없음)
- 결정 사항: (없음)
- 알려진 이슈: (없음)

## 체크리스트
- [x] build-exe.ps1 작성
- [x] exe 생성 및 실행
- [ ] 한글 파일명/경로 동작 확인 (GUI에서 미확인, CLI는 확인)
- [ ] 클린 환경 실행 검증 (Java 없는 PC에서 미확인)
- [x] 배포 zip (release/table_extract_v0.2.zip) + 사용법 README(docs/README.md)

## 구현 기록 (2026-12-07)
- `scripts/build-exe.ps1` 실행 → `dist/table_extract/table_extract.exe` (JRE 포함, 약 151MB).
- 개선 여지: jlink로 JRE 축소(`--add-modules java.desktop,java.logging,java.xml,java.naming,java.sql,jdk.unsupported`), zip 배포.

## 구현 기록 (2026-12-08, ui-redesign)
- `scripts/build-exe.ps1`: build.gradle 의 version 을 읽어 `--app-version`, 그리고 `--icon packaging\app.ico`, `--description`, `--vendor`, `--copyright` 지정. UTF-8 BOM 으로 저장(PowerShell 5.1 에서 한글 인자 유지). `-Xmx768m`.
- 아이콘: 앱이 Java2D 로 직접 그린다(`ui/theme/AppIcon`). `java -jar ... --gen-icons packaging` 으로 PNG(16~256)와 ICO 를 다시 만든다.
- 버전/빌드 날짜: `src/main/resources/app.properties` 를 Gradle `processResources` 가 치환 → 정보 창에 표시. 현재 버전 0.2.0.
- 확인: exe 파일 속성(FileDescription, ProductVersion 0.2.0), 인자로 폴더를 주면 큐에 추가되며 기동됨.
