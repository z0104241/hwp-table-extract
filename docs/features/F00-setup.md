# F00. 개발환경 / 프로젝트 골격

상태: 완료 (2026-12-07)

## 목표
JDK와 Gradle 프로젝트를 준비해 빈 앱이 빌드·실행되게 한다.

## 설계
- `winget install EclipseAdoptium.Temurin.17.JDK` (jpackage 포함 확인: `jpackage --version`)
- Gradle wrapper 생성, 의존성: hwplib, poi-ooxml, flatlaf, (test) junit5
- 패키지명 예: `kr.tableextract`
- 한글 경로/파일명(공백 포함)이 안 깨지도록 UTF-8 설정(`-Dfile.encoding=UTF-8`)

## 구현 기록 (작업 후 갱신)
- 변경 파일: settings.gradle, build.gradle, gradlew(.bat), gradle/wrapper, .gitignore, src/main/java/kr/tableextract/Main.java
- 결정 사항: JDK Temurin 17.0.21 (`C:Program Filesclipse Adoptiumjdk-17.0.21.10002-hotspot`). Gradle 8.14.3 wrapper, shadow 플러그인 com.gradleup.shadow 8.3.6, hwplib 1.1.11, POI 6.0.0, FlatLaf 3.8. 빌드 시 JAVA_HOME 지정 필요(PATH에 java 없음): `./gradlew.bat run`
- 알려진 이슈: (없음)

## 체크리스트
- [x] JDK 17 설치, java/jpackage 버전 확인
- [x] Gradle 프로젝트 생성, 빌드 성공
- [x] hwplib/POI/FlatLaf 의존성 해결
- [x] 빈 main 실행 확인
