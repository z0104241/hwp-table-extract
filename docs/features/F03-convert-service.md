# F03. 변환 서비스

상태: 완료 (취소는 대기 중 작업만 중단, 실행 중 작업은 끝까지 수행)

## 목표
파일 목록을 백그라운드 스레드에서 순차/병렬로 변환하고 상태 이벤트를 발행한다.

## 설계
- `ConvertJob{path, status, message, outputPath, tableCount}`, `JobStatus{WAITING, RUNNING, DONE, NO_TABLE, FAILED}`
- `ConvertService.submit(List<File>)`, `cancel()`, 리스너 `onStatusChanged(job)` (UI는 EDT로 전달)
- 실패는 파일 단위로 격리(예외 메시지 + 로그 파일 `logs/`).
- 스레드 수는 설정(기본 2~4).

## 구현 기록 (작업 후 갱신)
- 변경 파일: (없음)
- 결정 사항: (없음)
- 알려진 이슈: (없음)

## 체크리스트
- [x] 모델/상태 enum
- [x] 서비스 + 리스너
- [x] 오류 격리 및 로그
- [x] 취소 지원 (대기 작업만)
- [x] 단위 테스트

## 구현 기록 (2026-12-07)
- 파일: `service/ConvertService.java`, `model/ConvertJob.java`, `model/JobStatus.java`, `config/Settings.java`
- 설정 저장: `%APPDATA%/table_extract/settings.properties`. 출력 충돌: 번호 붙이기(기본)/덮어쓰기.
- CLI(검증용): `java -jar table_extract.jar --cli <출력폴더> <hwp...>`

## 변경 (2026-12-07) — 기본 출력 위치 = 다운로드 폴더
- `Settings.outputSameAsSource` 기본값 true → **false**, `outputDir` 기본값 = 사용자 다운로드 폴더(`Settings.defaultOutputDir()`: 레지스트리 User Shell Folders 의 Downloads GUID 조회, 실패 시 `%USERPROFILE%\Downloads`).
- 저장된 설정에 outputDir 이 비어 있으면 다운로드 폴더로 대체. `ConvertService.resolveOutput` 도 빈 값이면 다운로드 폴더 사용.
- 설정 창: "지정 폴더 (기본: 다운로드 폴더)", 찾아보기 대화상자는 현재 지정 폴더에서 시작.
- 이미 저장된 설정(%APPDATA%\table_extract\settings.properties)이 있으면 그 값이 우선 → 새 기본값을 보려면 파일 삭제.
- 테스트: `SettingsTest`.
