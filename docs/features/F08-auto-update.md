# F08. 자동 업데이트 (GitHub 릴리스)

## 목표
프로그램을 켤 때마다 GitHub 저장소(`z0104241/hwp-table-extract`, 공개)의 최신 릴리스를 조회해 새 버전이면 안내하고, 사용자가 동의하면 내려받아 교체 후 재시작한다.

## 설계
- 조회: `GET https://api.github.com/repos/<repo>/releases/latest` (토큰 없음, 인증 없는 호출 한도 시간당 60회 — 실행 시 1회라 충분). 초안/프리릴리스는 무시. 실패·오프라인이면 조용히 넘어감(로그만).
- 릴리스 규칙: 태그 `vX.Y.Z`, 첨부 `table_extract.zip`(버전 없는 고정 이름 — README 의 다운로드 버튼이 `releases/latest/download/table_extract.zip` 으로 항상 최신을 받음) + 체크섬(GitHub 가 제공하는 asset `digest` 또는 `table_extract.zip.sha256` 파일). 체크섬이 없으면 자동 설치를 하지 않고 릴리스 페이지만 연다.
- 안전장치: 다운로드 주소는 `https://github.com/<repo>/releases/download/` 로 시작해야 함. SHA-256 불일치 시 폐기. 설치 폴더에 쓸 수 없으면(Program Files 등) 자동 설치 대신 페이지 열기.
- 적용: `%APPDATA%\table_extract\update\apply.ps1`(UTF-8 BOM)을 숨김 PowerShell 로 실행하고 앱은 종료. 스크립트가 프로세스 종료 대기 → 임시 폴더에 zip 풀기 → `robocopy /E /IS /IT` 로 설치 폴더에 덮어쓰기(재시도 10회) → 새 버전에 없는 옛 `app\table_extract-*.jar` 삭제 → exe 재실행. 실패하면 메시지 상자 + `update\update.log`, 이전 버전은 그대로 실행됨.
- 설정/이력/프리셋은 `%APPDATA%\table_extract` 에 있어 교체와 무관하게 보존된다.
- 사용자 설정: `checkUpdates`(기본 켬, 설정 → 고급), `skipVersion`("이 버전 건너뛰기"). 도움말 → "업데이트 확인…" 은 수동 확인(최신이면 알림).
- 변환 중에는 설치하지 않는다(안내만).
- 개발 빌드(`version=dev`)와 jpackage exe 가 아닌 실행(`java -jar`)은 자동 설치를 하지 않는다.

## 구현 기록
- `service/UpdateService.java`(조회·비교·다운로드·적용), `service/MiniJson.java`(작은 JSON 파서), `ui/dialogs/UpdateDialog.java`, `MainFrame.checkForUpdates/exitForUpdate`, `Main`(시작 시 호출, CLI `--update-check`, `--update-apply` 검증용), `Settings.checkUpdates/skipVersion`.
- 릴리스 올리기: `scripts/release.ps1` — 환경 변수 `GH_TOKEN` 필요(저장소에 저장 금지). 버전은 `build.gradle` 의 `version`.

## 릴리스 절차
1. `build.gradle` 의 version 올림 → 커밋/푸시(`main`)
2. `$env:GH_TOKEN='...'; powershell -File scripts\release.ps1 -NotesFile notes.md`
3. 이전 버전 프로그램을 켜 보면 업데이트 안내가 뜬다.

## 알려진 한계 / 확인 필요
- 서명되지 않은 exe 라 SmartScreen 경고가 뜰 수 있음.
- 전체 zip(약 67MB)을 받는 방식. JRE 가 그대로인 경우 `app\*.jar` 만 받는 차등 업데이트는 미구현.
- 실제 GUI 에서의 안내 창/진행 막대는 사람이 확인해야 함(CLI 로 다운로드·적용 경로만 검증).
