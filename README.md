# 저금이 가계부 (Gagyebu)

안드로이드 가계부 앱입니다. 결제 알림(문자, 카드·은행 앱 푸시, 카카오톡 알림톡)을 자동으로 인식해 기록하는 것을 목표로 합니다.

## 기능

### 기본 (MVP)
- 수입·지출 수동 입력, 수정, 삭제
- 월별 내역 (날짜별 묶음, 월 수입·지출·합계)
- 통계: 카테고리별 도넛 차트와 비중, 결제수단별 비중, 최근 6개월 추이 막대 차트
- 기본 카테고리 자동 생성 (식비, 교통, 육아, 급여 등)
- 카테고리 관리: 추가, 이름·색 변경, 순서 변경, 삭제(내역이 있으면 다른 카테고리로 옮긴 뒤 삭제)
- 데이터는 기기 안(Room DB)에만 저장

### 결제 알림 자동 인식 (2단계)
- `NotificationListenerService`로 문자 앱, 카카오톡 알림톡, 카드·은행 앱 푸시를 읽습니다. **SMS 권한은 쓰지 않습니다.**
- 허용 목록(`CaptureSources`)에 없는 앱의 알림은 내용을 읽지 않고 버립니다. 카카오톡은 발신자가 금융기관 채널일 때만 처리합니다.
- 인식된 내역은 **확인 대기함**에 들어가고, 확정해야 내역·통계에 반영됩니다. 하단 탭에 대기 건수 배지가 뜹니다.
- **중복 제거**: 같은 문구(dedupKey) + 같은 금액·유형이 ±3분 안에 이미 있으면 버립니다 (문자 + 앱 푸시 + 알림톡 중복 대응).
- **승인취소**: 원거래가 대기 중이면 바로 지우고, 이미 확정됐으면 취소 내역을 대기함에 넣어 반영 시 원거래와 함께 삭제합니다.
- **무시하는 알림**: 카드대금 출금(이중 계산 방지), 승인거절, 광고, 인증번호, 결제 예정 안내
- **카테고리 자동 분류**: 사용자가 확정·수정한 가맹점 → 카테고리 규칙 > 가맹점 키워드 추측 > 기타
- **설정 화면**: 권한 사용 고지 후 알림 접근 설정으로 이동, 자동 인식 on/off, 알림 문구를 붙여넣어 보는 **인식 테스트**

### 해외 결제
- `USD 12.99`, `12.99USD`, `$9.99`, `1,500엔`, `30달러` 같은 외화 금액을 인식합니다.
- 승인 시점에는 원화 청구액이 정해지지 않는 경우가 많아 **외화만 기록**합니다 (`amount = 0`). 확인 대기함에서 원화를 입력해야 확정됩니다.
- 알림에 원화 금액이 함께 있으면 그 금액을 씁니다.

### 결제수단 (신용카드 / 체크카드 / 계좌 / 현금)
- 알림에서 자동 판별합니다.
  1. "체크"가 있으면 체크카드 (`[KB국민체크]`, `체크승인`, `체크카드출금`)
  2. 할부이거나 "신용"이 있으면 신용카드
  3. 카드사 알림이면 신용카드, 은행 알림이면 계좌
  4. 페이 앱(카카오페이 등)은 판별하지 않고 비워 둡니다
- 수동 입력과 수정 화면에서 고를 수 있습니다. 할부는 신용카드(또는 미지정)일 때만 선택할 수 있습니다.
- 내역 화면에서 결제수단별로 거를 수 있고, 위쪽 합계도 필터에 맞춰 바뀝니다.

### 할부
- `03개월`, `할부(3)`, `무이자할부 6개월` 같은 문구에서 개월 수를 읽고, 수동 입력에서도 고를 수 있습니다.
- 설정에서 기록 방식을 고릅니다.
  - **결제한 달에 전액 기록** (기본값): 승인 금액 그대로 한 건
  - **매월 나눠 기록**: 매월 같은 날짜로 회차별 내역 생성, 나머지는 첫 달에 더함
- 나눠 기록한 할부를 승인취소하거나 한 회차를 삭제하면 **묶음 전체**가 삭제됩니다.

### 지난 문자 가져오기
설정 → **지난 문자 가져오기**. 결과는 모두 **확인 대기함**에 들어가므로, 확인한 뒤에 확정하면 됩니다.
- **문자 검색** (`full` 빌드만): 기간을 고르면(기본값: 지난달 1일 ~ 오늘) 문자함(SMS·LMS)을 읽어 결제 문자만 골라냅니다. 처음 쓸 때 안내 후 문자 읽기 권한을 요청합니다.
- **붙여넣기 / 공유** (모든 빌드): 문자 앱에서 여러 개를 복사해 붙여넣거나, 문자 앱의 '공유'로 저금이 가계부를 고르면 바로 분석합니다. 빈 줄, `[Web발신]`, `[○○카드]` 머리말을 기준으로 메시지를 나눕니다.
- 이미 기록된 결제(알림으로 잡힌 것 포함)는 중복으로 건너뛰고, 승인취소는 원거래에 반영합니다.
- 카카오톡 알림톡은 문자함에 없으므로 가져올 수 없습니다.

#### 빌드 종류 (product flavor)
| flavor | 문자 읽기 권한 | 용도 |
|---|---|---|
| `play` | 없음 | 플레이스토어 제출용 |
| `full` | `READ_SMS` | 직접 설치(사이드로딩) / 정책 예외 신청용 |

`READ_SMS`는 구글 플레이의 제한 권한입니다. 'SMS 기반 금융 관리' 예외가 있지만 심사가 건별이라 승인을 장담할 수 없습니다. 그래서 스토어에는 `play`를 먼저 내고, 예외 신청은 별도로 시도하는 구성을 권장합니다.

#### 알려진 한계
- 파서는 흔한 형식을 기준으로 만든 범용 파서입니다. 테스트 문구도 직접 만든 예시라, **실제 카드사 알림으로 검증이 필요합니다.**
- `CaptureSources`의 금융 앱 패키지명은 공개 정보 기준이라 실제 기기에서 확인이 필요합니다. 특히 하나카드(하나Pay)는 출처가 한 곳뿐입니다.
- 결제수단 판별은 문구 기준 추정입니다. "체크" 표기 없이 오는 카드사 체크카드 알림은 신용카드로 잘못 분류될 수 있습니다.
- 이전 버전에서 기록한 내역은 결제수단이 비어 있습니다.
- 할부 분할 저장과 할부 취소 처리는 Room DB 계측 테스트가 아직 없습니다. 분할 계산(`InstallmentPlanner`)만 단위 테스트로 검증했습니다.
- 원화 금액이 없는 해외 결제의 승인취소는 원거래를 자동으로 찾지 못합니다.
- Android 13 이상에서 Play 스토어 밖에서 받은 APK는 '제한된 설정' 때문에 알림 접근을 바로 켜지 못할 수 있습니다. 앱 정보 화면의 메뉴에서 제한된 설정을 허용하면 됩니다.

### 디자인 (피치 + 민트)
| 내역 | 통계 | 카테고리 관리 | 다크 모드 |
|---|---|---|---|
| ![](docs/screenshots/light_1_transactions.png) | ![](docs/screenshots/light_2_stats.png) | ![](docs/screenshots/light_4_categories.png) | ![](docs/screenshots/dark_1_transactions.png) |

- 고정 파스텔 팔레트를 씁니다(`ui/theme/Theme.kt`). 폰 배경화면 색을 따라가는 동적 색상은 끄고 라이트·다크를 따로 정의했습니다.
- 제목·라벨은 둥근 글꼴 **주아체**(SIL OFL 1.1, `assets/licenses/Jua-OFL.txt`)이고, 본문과 금액은 읽기 쉬운 시스템 글꼴입니다.
- 카테고리 색도 파스텔 선택지 16가지입니다. 이전 버전의 진한 색은 DB v7 마이그레이션이 같은 계열 파스텔로 바꿉니다. 직접 고른 다른 색은 그대로 둡니다.
- 카테고리마다 **이모지**를 붙입니다. 편집 창에서 고를 수 있고, 새로 만들 때는 이름을 보고 추천합니다(예: "강아지 사료" → 🐶). 기존 카테고리에는 DB v6 마이그레이션이 이모지를 채웁니다.

#### 마스코트와 말투
<img src="docs/screenshots/mascot_moods.png" width="360" alt="마스코트 표정: 기본, 꾸벅꾸벅, 신남">

- 마스코트 **저금이**(저금통 아기돼지)는 표정이 셋입니다: 기본(확인함이 비었을 때), 꾸벅꾸벅(내역·통계가 비었을 때), 신남(가져오기 완료). 처음 나타날 때 한 번 통통 튀어 들어옵니다.
- 안내 문구는 모두 "~해요" 말투로 통일했습니다.
- 저장하면 "기록했어요! 🎉" 토스트와 짧은 진동이 나옵니다. 저장·확정 버튼과 + 버튼은 누르면 살짝 튀어요.
- 통계 도넛 차트는 조각 사이에 틈을 두고 그려지며 나타나고, 가운데에 가장 많이 쓴 카테고리의 이모지를 보여 줍니다.

#### 화면 캡처 테스트
기기 없이 JVM(Robolectric + Roborazzi)에서 실제 앱 화면을 PNG로 그립니다. 디자인을 바꾼 뒤 비교할 때 씁니다.
```bash
./gradlew testPlayDebugUnitTest --tests 'com.dokkl.gagyebu.screenshot.*' -Pscreenshots
```
결과는 `app/build/outputs/roborazzi/{light,dark}/` 에 저장됩니다. `-Pscreenshots` 를 빼면 화면을 그려 보기만 하고 파일은 만들지 않습니다.

### 내 카드 (신용·체크 구분)
결제 문구에 "체크"·"신용" 표시가 있으면 그대로 따르고, 없으면 카드사 알림은 신용카드로 추정합니다. 추정이 틀리는 카드는 **내 카드**에 등록합니다.

- 문구의 카드 번호 표기(`신한복지(0123)승인` → `0123`, `카드 하나0*5*` → `0*5*`)로 카드를 구분합니다 (`CardIdExtractor`).
- '지난 문자 가져오기' 결과의 **내 카드**에서 카드별로 신용·체크를 고르면, 그 가져오기와 이후 자동 인식에 모두 적용됩니다. 설정 탭의 **내 카드**에서 바꾸거나 지울 수 있습니다.
- 카드 번호 표기가 없는 문구는 구분할 수 없어 추정을 그대로 씁니다. 이미 기록된 내역은 바뀌지 않습니다.

### AI 도움 (실험, 기기 안 AI)
규칙으로 안 되는 곳에서만 **기기 안에서 도는 AI**(ML Kit GenAI Prompt API, Gemini Nano)의 도움을 받습니다. 설정 탭에서 켜야 하고(기본 꺼짐), Gemini Nano 를 지원하는 기기에서만 동작합니다. 지원하지 않는 기기에서는 스위치가 꺼진 채 나머지 기능이 그대로 동작합니다.

- **카테고리 추천** (`AiCategoryPrompt`): 학습 규칙과 키워드로 못 정해 "기타"가 된 가맹점만 묻습니다. 카테고리 목록에 있는 이름과 정확히 맞는 답만 받아들이고, 가맹점마다 한 번만 묻습니다.
- **처음 보는 알림 읽기** (`AiPaymentPrompt`): 규칙 파서가 못 읽었지만 금액과 결제 낱말이 있는 알림만 묻습니다. 모델이 숫자를 지어낼 수 있으므로 **금액과 가맹점이 알림 글자에 실제로 있을 때만** 받아들입니다. 시각은 알림 수신 시각을 씁니다. 실시간 알림에만 적용합니다(지난 문자 가져오기는 대상 아님).
- AI 가 도운 내역은 `transactions.aiAssist`(v8)에 표시되어 확인 대기함에 ✨ 안내가 붙습니다. 사용자가 확정해야 기록되고, 확정한 카테고리만 학습 규칙이 됩니다.
- **인터넷 권한**: ML Kit 이 사용 통계 전송용으로 `INTERNET`·`ACCESS_NETWORK_STATE` 를 끼워 넣어서 `AndroidManifest.xml` 에서 `tools:node="remove"` 로 뺍니다. 추론은 AICore 시스템 서비스 연결(`BIND_SERVICE`)로 하므로 인터넷이 필요 없습니다. 라이브러리를 올리면 병합 매니페스트를 다시 확인하세요.
- **모델 파일 직접 넣기 (full 빌드만, 실험)**: Gemini Nano 를 지원하지 않는 기기(예: 갤럭시 S23)를 위해 [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) 실행기를 넣었습니다. 설정 탭에서 `.litertlm` 모델 파일(예: Gemma 3 1B, 약 500MB)을 고르면 앱 전용 저장공간으로 복사하고(`LocalModelImporter`), 그 뒤로는 그 모델이 Gemini Nano 대신 답합니다(`CompositeAi`). 추론은 앱 프로세스 안에서 돌고 인터넷을 쓰지 않습니다. 설정의 "카테고리 물어보기"로 답과 걸린 시간을 바로 볼 수 있습니다. 실행기가 딸려 들여오는 포그라운드 서비스·WorkManager 권한은 `src/full/AndroidManifest.xml` 에서 뺍니다. play 빌드에는 실행기가 들어가지 않습니다(`NoLocalModel`).
- 실제 모델 호출은 지원 기기에서만 확인할 수 있습니다. 단위 테스트는 프롬프트·답 검증(`AiPromptTest`)과 호출 조건(`AiAssistTest`, 가짜 모델)을 검증합니다.

### 저금이 리포트 (통계 탭, 지출)
모두 기기 안에서 계산합니다. LLM이나 서버를 쓰지 않습니다. 코드는 `domain/insight/` 에 있고, 순수 JVM 단위 테스트로 검증합니다.

- **리포트** (`MonthlyReportBuilder`): 총지출, 지난달 비교, 가장 많이 쓴 카테고리, 크게 늘어난 카테고리(1만 원 이상이면서 30% 이상), 이번 달 예상 지출, 돈을 안 쓴 날. 진행 중인 달은 지난달의 **같은 기간**(1일~오늘과 같은 날)과 비교합니다.
- **매달 나가는 돈** (`RecurringDetector`): 같은 가맹점이 연속 3달 이상, 한 달에 한 번, 금액 ±15%, 결제일 ±5일(월말·월초에 걸친 경우 포함)이고 최근 45일 안에 나갔으면 반복 지출로 봅니다. 할부 회차는 뺍니다.
- **두 번 결제됐나요?** (`DuplicateDetector`): 같은 가맹점, 같은 금액이 결제 시각 30분 안(자동 인식)이거나, 같은 날 기록 시각 5분 안(직접 입력)이면 알려 줍니다. "두 번 산 게 맞아요"를 누르면 그 쌍은 다시 보이지 않습니다. 3분 안의 같은 금액 알림은 자동 인식 단계에서 이미 하나로 합쳐집니다.

## 기술 스택

| 영역 | 사용 | Spring 개발자 관점 |
|---|---|---|
| 언어 | Kotlin | |
| UI | Jetpack Compose, Material 3 | |
| DB | Room (SQLite) | JPA + Repository 와 비슷한 역할 |
| DI | Hilt | Spring DI (`@Inject` = 생성자 주입, `@Module` = `@Configuration`) |
| 비동기 | Coroutines, Flow | Reactor `Flux` 와 비슷한 반응형 스트림 |
| 차트 | Compose Canvas로 직접 구현 | 외부 라이브러리 의존성 없음 |

## 구조

```
app/src/main/java/com/dokkl/gagyebu/
├── data/
│   ├── local/        # Room 엔티티, DAO, DB, 기본 카테고리 시드
│   └── repository/   # LedgerRepository (Service 계층 역할)
├── di/               # Hilt 모듈
├── domain/           # enum, 집계 모델
├── capture/          # 알림 리스너, 허용 목록, 파서, 카테고리 추측, 저장 처리
├── ui/
│   ├── transactions/ # 내역 화면 (+ ViewModel)
│   ├── entry/        # 추가·수정 화면
│   ├── stats/        # 통계 화면
│   ├── inbox/        # 확인 대기함
│   ├── settings/     # 알림 접근 권한, 인식 테스트
│   ├── components/   # 월 선택, 도넛·막대 차트, 수입/지출 토글
│   ├── navigation/   # 하단 탭, 화면 이동
│   └── theme/
└── util/             # 금액·날짜 포맷
```

## 앱 아이콘

<img src="store/icon-512.png" width="96" alt="앱 아이콘">

- 민트 배경 위에서 동전을 넣는 마스코트 **저금이**(저금통 아기돼지)입니다.
- 적응형 아이콘(벡터): `res/drawable/ic_launcher_{background,foreground,monochrome}.xml`
- 돼지 모양은 `scripts/gen_mascot.py` 가 마스코트·아이콘 XML을 함께 만듭니다. 모양을 바꿀 때는 XML이 아니라 스크립트를 고친 뒤 다시 실행하세요.
- `minSdk` 26이라 크기별 PNG 없이 벡터 하나로 모든 해상도를 처리합니다.
- `monochrome`은 Android 13 이상의 테마 아이콘용입니다.
- 플레이스토어 등록용 512×512 PNG: `store/icon-512.png`. 화면 캡처 테스트(`MascotScreenshotTest.storeIcon`)가 `app/build/outputs/roborazzi/icon-512.png` 로 다시 그려 줍니다.

## 빌드

Android Studio(최신 안정판)에서 프로젝트 폴더를 열면 Gradle Sync 후 바로 실행할 수 있습니다.

```bash
./gradlew installFullDebug     # 연결된 휴대폰에 설치 (문자 검색 포함)
./gradlew assembleFullDebug    # full 디버그 APK
./gradlew assemblePlayRelease  # 스토어 제출용 (문자 권한 없음)
./gradlew testFullDebugUnitTest testPlayDebugUnitTest  # 단위 테스트
```

### 릴리즈 서명
플레이스토어는 **Play 앱 서명**을 씁니다. 개발자가 만든 **업로드 키**로 서명해 올리면, 구글이 보관하는 앱 서명 키로 다시 서명해서 배포합니다.

1. 업로드 키 만들기 (한 번만): 아래 스크립트가 `keystore/upload-keystore.jks` 와 `keystore.properties` 를 만듭니다. 두 파일은 git에 올라가지 않습니다.
   ```bash
   ./scripts/create-upload-keystore.sh
   ```
   직접 만들려면 `keystore.properties.example` 을 `keystore.properties` 로 복사해 값을 채우세요.
2. 스토어 제출용 번들 만들기: `app/build/outputs/bundle/playRelease/app-play-release.aab`
   ```bash
   ./gradlew bundlePlayRelease
   ```
3. CI에서는 `keystore.properties` 대신 환경변수 `GAGYEBU_KEYSTORE_FILE`, `GAGYEBU_KEYSTORE_PASSWORD`, `GAGYEBU_KEY_ALIAS`, `GAGYEBU_KEY_PASSWORD` 를 씁니다.

- 서명 정보가 하나도 없으면 릴리즈는 서명 없이 빌드됩니다. 일부만 있으면 빌드가 멈춥니다.
- **키스토어 파일과 비밀번호는 꼭 백업하세요.** 업로드 키를 잃어버려도 Play Console에서 재설정을 요청할 수는 있지만, 처리되는 동안 업데이트를 올릴 수 없습니다.
- 스토어에서 받은 앱은 구글의 앱 서명 키로 서명돼 있습니다. 그래서 직접 빌드한 `full` 릴리즈 APK로 덮어 설치할 수 없습니다. 바꾸려면 지우고 다시 설치해야 하고, 이때 데이터도 지워집니다.

라이브러리 버전은 `gradle/libs.versions.toml` 에 모여 있습니다. `compileSdk`·`targetSdk` 는 36(Android 16)으로, 2026년 8월 31일부터 적용된 플레이 요건(새 앱·업데이트는 API 36 이상)을 맞춥니다.

- 빌드 도구는 **AGP 8.13**(8.x의 마지막)에 머물러 있습니다. AGP 9는 Kotlin 플러그인 구조가 크게 바뀌어 따로 옮겨야 합니다.
- 그래서 AGP 9.1·compileSdk 37 을 요구하는 최신 라이브러리는 쓸 수 없고, 그 직전 버전으로 맞췄습니다: Compose BOM 2026.06.01, core 1.18, lifecycle 2.10, navigation 2.9, hilt-navigation-compose 1.3, Hilt 2.58(2.59부터 AGP 9 필요).
- 다음 해 요건(API 37)이 오기 전에 AGP 9로 옮기고 라이브러리를 함께 올리세요.

## 플레이스토어 출시 자료

| 자료 | 위치 |
|---|---|
| 등록정보·데이터 보안·금융 기능·콘텐츠 등급 답변 초안 | [`store/listing.md`](store/listing.md) |
| 휴대전화 스크린샷 (1080×1920, 6장) | `store/screenshots/01.png` ~ `06.png` |
| 그래픽 이미지 (1024×500) | `store/feature-graphic.png` |
| 앱 아이콘 (512×512) | `store/icon-512.png` |
| 개인정보처리방침 | `docs/privacy.html` → https://dokkl.github.io/gagyebu/privacy.html |

### 스토어 이미지 다시 만들기
스크린샷은 실제 화면을 Roborazzi 로 캡처한 뒤 문구와 배경을 입혀 만듭니다. 화면을 바꿨다면 아래 두 단계로 다시 만드세요.

```bash
./gradlew testPlayDebugUnitTest -Pscreenshots
python3 scripts/make_store_assets.py
```

- 첫 줄이 `app/build/outputs/roborazzi/` 에 화면(`StoreLight`·`StoreDark`, 360×640dp)과 그래픽 이미지 원본(`FeatureGraphicTest`)을 그립니다.
- 둘째 줄은 Pillow 가 필요합니다(`pip install pillow`). 문구는 스크립트의 `PAGES` 에서 고칩니다.
- 제목 글꼴 Jua 에는 가운뎃점(·) 같은 일부 문자가 없습니다. 스크립트가 없는 글자를 찾으면 멈추니 다른 문자로 바꾸세요.

### 개인정보처리방침 페이지 (GitHub Pages)
`docs/` 폴더를 GitHub Pages 로 공개해 개인정보처리방침 URL 로 씁니다.

1. GitHub 저장소 → **Settings → Pages**
2. Source: **Deploy from a branch**, Branch: **main**, 폴더: **/docs** → Save
3. 1~2분 뒤 https://dokkl.github.io/gagyebu/privacy.html 이 열리는지 확인

저장소가 공개(public)여야 무료 계정에서 Pages 를 쓸 수 있습니다. 앱이 정보를 처리하는 방식(권한, 백업, 외부 전송)이 바뀌면 이 페이지와 `store/listing.md` 의 데이터 보안 답변을 함께 고치세요.

## 데이터 모델

- `categories`: 이름, 유형(INCOME/EXPENSE), 색상, 정렬 순서
- `transactions`: 유형, 금액(원 단위 `Long`), 카테고리, 날짜(`LocalDate` → epochDay), 사용처, 메모, 
  `source`(MANUAL/NOTIFICATION), `status`(PENDING/CONFIRMED), `rawText`, `dedupKey`(UNIQUE)

  v2: `occurredAt`(결제 시각), `institution`, `isCancellation`, `cancelsTransactionId`
  v3: `foreignCurrency`, `foreignAmount`, `installmentMonths`, `installmentIndex`, `installmentGroupId`
  v4: `paymentMethod` (CREDIT_CARD / CHECK_CARD / BANK / CASH)
  v8: `aiAssist` (기기 안 AI 가 도운 내역 표시: CATEGORY / PARSED)
- `merchant_category_rules` (v2): 가맹점 → 카테고리 학습 결과

통계와 내역에는 `CONFIRMED` 상태만 집계합니다. 스키마 변경은 Room AutoMigration(`app/schemas/`)으로 관리합니다.

## 로드맵

1. **MVP**: 수동 입력, 내역, 통계 ✅
2. **자동 인식**: 알림 리스너, 권한 고지, 범용 파서, 확인 대기함, 중복 제거 ✅ (실제 알림으로 검증 필요)
3. **비공개 테스트**: 테스터 모집, 인식 실패 신고 기능
4. **출시**: 개인정보처리방침, 데이터 보안 섹션, 스토어 등록 정보
5. **(선택) Spring Boot 서버**: 파서 규칙 원격 배포, 백업·동기화
