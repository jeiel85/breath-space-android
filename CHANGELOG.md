# 변경 이력 (CHANGELOG.md)

Breath Space 프로젝트의 버전별 변경 사항 일지입니다.

---

## [v1.0.1] - 2026-12-25

### 앱 아이콘 교체 및 리마인더·호흡 세션 결함 수정

#### 1. 앱 아이콘 (`chore`, `graphics`)
- 런처 아이콘을 새로 그린 그림(짙은 남색 바탕의 유리 구슬과 물결 고리)으로 바꿨습니다. 적응형 아이콘의 전경은 `drawable-nodpi/ic_launcher_art.webp`, 배경은 단색 `ic_launcher_art_bg`(`#161E3E`)입니다.
- `mipmap-*/ic_launcher*.webp` 10개(Android 7.x에서 쓰는 비트맵)가 첫 커밋부터 디코딩되지 않는 깨진 파일이어서 새 그림으로 다시 만들었습니다.
- 알림의 작은 아이콘은 기존 벡터(`ic_launcher_foreground`)를 그대로 씁니다.
- 원본 그림은 `art/icon-1024.png`, `art/icon-512.png`에 둡니다. `store-graphics/`의 Play 등록정보 아이콘과 그래픽은 이 버전에서 바꾸지 않았습니다.

#### 2. 리마인더 (`fix`)
- 테스트 알림을 보내면 알림 일정이 매일 20:00 1회로 바뀌고, 꺼 둔 알림까지 켜지던 문제를 고쳤습니다.
- 재부팅, 앱 업데이트, 시각·시간대 변경 뒤에 저장된 설정으로 알림을 다시 예약합니다(`RECEIVE_BOOT_COMPLETED` 권한 추가).
- 알림을 띄우다 오류가 나도 다음 알림은 예약합니다.
- 하루 2·3회 알림에서 자정을 넘는 시각의 알림이 오늘이 아니라 내일로 밀리던 계산을 고쳤습니다.
- Android 13 이상에서 알림 권한 없이 알림을 켜거나 테스트 알림을 누르면 권한을 요청하고, 거부되면 안내를 띄웁니다.

#### 3. 호흡 세션 (`fix`)
- 세션이 설정한 시간보다 오래 걸리던 문제를 고쳤습니다(타이머를 단조 시계 기준으로 계산).
- 화면 회전 같은 구성 변경 때 세션이 처음부터 다시 시작하던 문제를 고쳤습니다.
- 세션 완료 화면에서 시스템 뒤로가기로 나가도 세션을 기록하고, 두 번 기록되지 않게 했습니다.
- 앱 프로세스가 종료됐다가 복원될 때 세션 길이와 시작 전 기분이 기본값으로 돌아가던 문제를 고쳤습니다.

#### 4. 빌드·배포 (`chore`, `test`)
- Play 비공개 테스트(`alpha`) 업로드를 GitHub Actions(`play-release.yml`)로 옮겼습니다. `v*` 태그 push 또는 수동 실행으로 시작합니다.
- 인자를 하나로 붙여 넘기던 `gradlew` 스크립트를 Gradle 9.3.1 공식 wrapper로 교체했습니다.
- 단위 테스트(JVM·Robolectric)와 PR용 CI(`ci.yml`: 단위 테스트 + 디버그 빌드)를 추가했습니다.
- 서명 키 별칭을 환경 변수 `KEY_ALIAS`로도 받습니다(기본 `upload`).
- 설정 화면의 버전 표기를 `1.0.1`로 맞췄습니다.

#### 5. 문서 (`docs`)
- 랜딩 페이지의 GitHub 저장소 링크를 현재 저장소 이름(`breath-space-android`)으로 고쳤습니다.

---

## [v1.0.0] - 2026-05-27

### 🚀 최초 공식 릴리즈 빌드 및 뼈대 리포지토리 구축

이 버전은 AI Studio에서 기본 추출된 프로토타입 소스를 바탕으로, 실제 프로덕션 출시 및 스토어 등록이 가능하도록 코드 전반과 빌드 환경을 체계적으로 개선한 최초 공식 배포 빌드입니다.

#### 1. 빌드 엔진 및 빌드 도구 안정화 (`chore`, `build`)
- **Gradle 멀티 모듈 지원 수립**: 비어 있던 프로젝트 루트 레벨에 `settings.gradle.kts` 및 `build.gradle.kts`를 수립하고 `:app` 모듈 통합.
- **버전 카탈로그 세팅**: `bebecup-android` 프로젝트에서 안정성이 검증된 `libs.versions.toml` 버전을 이식하여 `ksp`, `secrets`, `roborazzi` 및 Android 16 (API 36) SDK 빌드 환경 동기화.
- **Firebase BOM 추가**: 종속성 카탈로그에 Firebase BOM `"33.10.0"`을 이식하여 유연한 확장성 확보.

#### 2. 패키지 치환 및 모형 데이터 영구 제거 (`refactor`)
- **글로벌 패키지 이름 쇄신**: 템플릿 패키지명이던 `com.example`을 실제 마켓 등록용 ID인 `com.jeiel85.breathspace`로 치환.
- 16개 이상의 코틀린 소스 파일의 `package` 및 `import` 선언 일체 변경.
- 리소스 액세스용 빌드 아웃풋 클래스(`com.jeiel85.breathspace.R`) 참조 수정.
- `app/build.gradle.kts`의 `namespace` 및 `applicationId` 정적 재구성.

#### 3. 릴리즈 키 생성 및 빌드 보안 수립 (`chore`, `security`)
- **upload-key 신규 발급**: 마켓 배포용 서명인 `my-upload-key.jks`를 로컬에 새롭게 생성하고 `app/build.gradle.kts` 서명 구성을 fallback 연동하여 보안 수준 향상.
- 디버그 테스트용 `debug.keystore.base64` 디코더 디바이스 복구.

#### 4. 브랜딩 및 Play Store 등록 준비 (`docs`, `graphics`)
- **Key Visual 디자인**: 깃허브 메인을 수놓을 수려한 중심 그라데이션 글래스모피즘 베일 그래픽 생성 및 연동.
- **Play Store 그래픽 완료**: 스토어 규격(512×512 앱 아이콘, 1024×500 피처 배너)을 생성하여 `store-graphics/` 디렉토리에 전용 배치.
- **다국어 스토어 카피라이팅**: 한국어와 영어 두 버전으로 메인 타이틀, 80자 간략 소개, 4000자 상세 매뉴얼을 사전 제작 완료.
- **가이드라인 구축**: 이 버전 관리를 계도하는 `AGENTS.md` 지침서와 `LICENSE` 라이선스 배포 완료.

#### 5. Play Store 출시 감사 대응 (`fix`, `docs`, `graphics`)
- `versionName`을 `CHANGELOG.md` 및 README의 `v1.0.0` 표기와 동일한 SemVer 형식으로 동기화.
- Play Console 민감 권한 심사 부담을 낮추기 위해 정확 알람 권한(`SCHEDULE_EXACT_ALARM`)을 제거하고 일반 알람 예약으로 변경.
- 감정 로그와 세션 기록이 클라우드 백업/기기 이전으로 복원되지 않도록 백업 정책을 비활성화하고, 개인정보 문구를 실제 로컬 저장 동작과 일치하도록 정정.
- `store-graphics/` 및 `store-graphics/play-console-current/`의 앱 아이콘과 피처 그래픽을 Play Store 요구 규격(512×512, 1024×500)으로 재생성.
- `<ko>` 및 `<en>` 태그가 포함된 Play Console 릴리즈 노트 파일을 추가.
- Play Console 제출용 AAB와 릴리즈 노트 TXT를 바탕화면으로 내보내는 `:app:exportReleaseToDesktop` Gradle task를 추가.
