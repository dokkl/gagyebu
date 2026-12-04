# 가계부 (Gagyebu)

안드로이드 가계부 앱입니다. 결제 알림(문자, 카드·은행 앱 푸시, 카카오톡 알림톡)을 자동으로 인식해 기록하는 것을 목표로 합니다.

## 현재 단계: MVP (로컬 전용)

- 수입·지출 수동 입력, 수정, 삭제
- 월별 내역 (날짜별 묶음, 월 수입·지출·합계)
- 통계: 카테고리별 도넛 차트와 비중, 최근 6개월 추이 막대 차트
- 기본 카테고리 자동 생성 (식비, 교통, 급여 등)
- 데이터는 기기 안(Room DB)에만 저장하고, 권한은 요청하지 않습니다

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
├── capture/          # 2단계 자동 인식용 인터페이스와 금액 추출기
├── ui/
│   ├── transactions/ # 내역 화면 (+ ViewModel)
│   ├── entry/        # 추가·수정 화면
│   ├── stats/        # 통계 화면
│   ├── components/   # 월 선택, 도넛·막대 차트, 수입/지출 토글
│   ├── navigation/   # 하단 탭, 화면 이동
│   └── theme/
└── util/             # 금액·날짜 포맷
```

## 빌드

Android Studio(최신 안정판)에서 프로젝트 폴더를 열면 Gradle Sync 후 바로 실행할 수 있습니다.

```bash
./gradlew assembleDebug        # 디버그 APK
./gradlew testDebugUnitTest    # 단위 테스트 (금액 추출기, 포맷터)
```

라이브러리 버전은 `gradle/libs.versions.toml` 에 모여 있습니다. 플레이스토어 출시 전에 Android Studio의 업데이트 제안에 따라 AGP, Compose BOM, `targetSdk` 를 최신으로 올리세요. 플레이는 매년 최소 `targetSdk` 기준을 올립니다.

## 데이터 모델

- `categories`: 이름, 유형(INCOME/EXPENSE), 색상, 정렬 순서
- `transactions`: 유형, 금액(원 단위 `Long`), 카테고리, 날짜(`LocalDate` → epochDay), 사용처, 메모, 
  `source`(MANUAL/NOTIFICATION), `status`(PENDING/CONFIRMED), `rawText`, `dedupKey`(UNIQUE)

`source`, `status`, `rawText`, `dedupKey` 는 2단계 자동 인식을 위해 미리 만들어 둔 컬럼입니다.
통계와 내역에는 `CONFIRMED` 상태만 집계합니다.

## 로드맵

1. **MVP**: 수동 입력, 내역, 통계 ← 현재
2. **자동 인식**: `NotificationListenerService`, 권한 사용 고지 화면, 카드사별 파서, 확인 대기함, 중복 제거
   - SMS 권한은 플레이 정책상 사용하지 않고, 문자 앱의 알림을 읽는 방식으로 처리합니다
   - 허용 목록에 있는 앱의 알림만 처리하고 나머지는 즉시 버립니다
3. **비공개 테스트**: 테스터 모집, 인식 실패 신고 기능
4. **출시**: 개인정보처리방침, 데이터 보안 섹션, 스토어 등록 정보
5. **(선택) Spring Boot 서버**: 파서 규칙 원격 배포, 백업·동기화
