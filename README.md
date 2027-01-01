# 숨 쉴 틈 (Breath Space)

깊은 바다의 해파리를 따라 숨을 고르는 안드로이드 앱입니다. 들이마시면 해파리가 부풀고, 내쉬면 오므라듭니다.

An Android app for paced breathing. A jellyfish in a deep sea swells as you breathe in and closes as you breathe out. No account, no internet, no ads.

![숨 쉴 틈](docs/assets/key-visual.png)

- **기분에 맞춘 네 가지 숨**: 들숨 4·머묾 2·날숨 6, 들숨 4·날숨 8, 들숨 5·날숨 5, 4·4·4·4
- **내 숨대로**: 누르는 동안 들이마시고 떼면 내쉽니다.
- **물소리와 진동**: 소리는 그 자리에서 만들고, 진동으로 눈을 감고도 따라갑니다.
- **기록 바다**: 한 번 숨 쉴 때마다 해파리가 한 마리씩 늘어 달마다 하나의 바다가 됩니다.
- **기기 안에만**: 기록은 기기에만 있고, 앱에는 인터넷 권한이 없습니다.

숨을 고르는 것을 돕는 앱이며, 병을 진단하거나 치료하지 않습니다.

---

## 구조

Kotlin, Jetpack Compose, OpenGL ES 3.0, Room으로 만들었습니다. 화면 하나(`MainActivity`)에 `BreathViewModel` 하나를 두는 MVVM입니다.

```text
app/src/main/
  assets/sea/            해파리와 물의 셰이더(GLSL), 생김새와 물빛 값(JSON)
  java/com/jeiel85/breathspace/
    BreathViewModel.kt   어느 화면인지, 하고 있는 숨, 기록 저장
    session/             숨의 단계와 시간 계산(안드로이드와 무관)
    sea/                 바다 그리기. SeaSurface가 숨을 받아 SeaRenderer로 그림
    sense/               물소리 합성과 진동
    ui/                  Compose 화면. 바다에 하는 말은 `Sea`를 거침
    data/                Room 기록과 설정
    receiver/            알림 걸기와 재부팅 뒤 되살리기
tools/sea/               휴대폰 없이 바다를 그려 보는 미리보기(헤드리스 크롬)
store-graphics/          Play 스토어 그림과 문구
```

바다의 한 장면을 PC에서 그려 보려면 `python tools/sea/preview.py 결과.png 700x1120 kind:moon,water:night,t:3.9`을 씁니다.

---

## 🚀 빠른 시작 (Quick Start)

### 빌드 및 실행 요구조건

- **JDK**: 17 이상
- **Android SDK**: Platform 36
- **Android Build Tools**: 36.0.0

### 빌드 방법

프로젝트 루트 디렉토리에서 아래 명령어로 로컬 빌드 및 테스트를 수행할 수 있습니다.

**Windows PowerShell**:
```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

**Linux / macOS / CI**:
```bash
./gradlew test
./gradlew assembleDebug
```

---

## 🔐 릴리즈 빌드 및 서명 정책

릴리즈 APK 및 AAB는 보안을 위해 로컬 환경 변수 주입을 지원합니다. Play Console 업로드 전에는 로컬 `.keystore/my-upload-key.jks`를 백업해두거나 아래 환경 변수를 명시해 실제 업로드 키로 서명해야 합니다.

- `KEYSTORE_PATH`
- `STORE_PASSWORD`
- `KEY_PASSWORD`
- `KEY_ALIAS` (선택, 기본 `upload`)

```bash
# signed release APK 및 AAB 동시 빌드
./gradlew assembleRelease bundleRelease

# Play Console 제출용 AAB/TXT를 바탕화면으로 내보내기
./gradlew :app:exportReleaseToDesktop
```

### GitHub 릴리스 APK

GitHub에 올리는 APK는 Play와 다른 키로 서명합니다. `-Pchannel=github`를 붙이면 `.keystore/github-release-signing.properties`(`storeFile`·`storePassword`·`keyAlias`·`keyPassword`)의 키를 쓰고, 파일이 없거나 채널 이름이 틀리면 빌드가 멈춥니다. 붙이지 않으면 Play 키로 서명합니다.

```bash
./gradlew :app:assembleRelease -Pchannel=github
```

- 서명이 달라 Play 판과 GitHub 판은 서로 덮어 설치할 수 없습니다. 바꾸려면 앱을 지우고 다시 설치해야 하며, 지울 때 기기 안의 기록도 함께 지워집니다.

### Play 출시 (GitHub Actions)

Play 업로드는 [`.github/workflows/play-release.yml`](.github/workflows/play-release.yml)이 합니다. 올리는 트랙은 지금 쓰는 비공개 테스트(`alpha`) 하나이며, 프로덕션에는 올리지 않습니다.

1. `app/build.gradle.kts`의 `versionCode`(+1)·`versionName`, `CHANGELOG.md`(`## [vX.Y.Z]` 항목), README의 현재 버전, `store-graphics/play-console-current/release-notes.txt`(`<ko-KR>`·`<en-US>` 블록, 각 500자 이하)를 맞춰 main에 머지합니다.
2. `vX.Y.Z` 태그를 push하면 승인을 기다리지 않고 워크플로가 바로 돕니다(환경 `play`는 main과 `v*` 태그로만 제한돼 있습니다). 단위 시험 → AAB 빌드 → 업로드 키 SHA-256 고정값 확인 → `alpha` 업로드 → 트랙 상태 출력 순서입니다. AAB와 출시 노트는 Actions 아티팩트로 30일 남습니다.
3. 태그 없이 돌리려면 Actions 화면에서 **Play release → Run workflow**(version, `dry_run`)를 씁니다. `dry_run`은 빌드·서명 확인·트랙 조회까지만 하고 올리지 않습니다.

- 태그 하나에 Play 업로드는 이 워크플로 한 번뿐입니다(이 저장소에 다른 릴리스 워크플로는 없습니다). 태그 push로 올린 버전을 `exportReleaseToDesktop` 산출물로 Play Console에 또 올리지 마세요 — 같은 `versionCode`는 Play가 거부합니다. 바탕화면 내보내기는 로컬 보관·수동 확인용으로만 씁니다.
- 비밀값(업로드 키스토어 base64, 스토어/키 비밀번호, 별칭, Play 서비스 계정 키)은 환경 `play`의 Secrets에만 있습니다. 업로드 키를 바꾸면 Secrets와 워크플로의 `UPLOAD_CERT_SHA256`을 함께 고쳐야 합니다.
- 업로드 스크립트 [`tools/play-publish.ps1`](tools/play-publish.ps1)은 전역 스킬 `play-publish` 스크립트의 복사본입니다.

현재 버전: `v2.0.0`

---

## 📄 라이선스 (License)

본 프로젝트는 **MIT License** 하에 제공됩니다. 상세한 내용은 [LICENSE](LICENSE) 파일을 확인하세요.
