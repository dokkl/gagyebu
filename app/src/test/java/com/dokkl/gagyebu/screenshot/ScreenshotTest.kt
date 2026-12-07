package com.dokkl.gagyebu.screenshot

import com.dokkl.gagyebu.ui.theme.Jua
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import com.dokkl.gagyebu.ui.components.MascotMood
import com.dokkl.gagyebu.ui.components.Mascot
import com.dokkl.gagyebu.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dokkl.gagyebu.MainActivity
import com.dokkl.gagyebu.data.local.CategoryDao
import com.dokkl.gagyebu.data.local.TransactionDao
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.components.CategoryEditorDialog
import com.dokkl.gagyebu.ui.theme.GagyebuTheme
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import javax.inject.Inject

/**
 * 주요 화면을 PNG 로 남긴다. 디자인 변경 전후 비교용.
 *   ./gradlew testPlayDebugUnitTest --tests 'com.dokkl.gagyebu.screenshot.*' -Pscreenshots
 * 결과: app/build/outputs/roborazzi/light, roborazzi/dark 폴더
 * (-Pscreenshots 가 없으면 화면을 그려 보기만 하고 파일은 만들지 않는다)
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
abstract class ScreenshotTestBase(private val mode: String, private val withData: Boolean = true) {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var transactionDao: TransactionDao
    @Inject lateinit var categoryDao: CategoryDao

    @Before
    fun seed(): Unit = runBlocking {
        hilt.inject()
        if (!withData) return@runBlocking
        val today = LocalDate.now()
        suspend fun cat(name: String, type: TransactionType = TransactionType.EXPENSE) =
            categoryDao.findIdByName(name, type)!!
        fun day(minus: Long) = today.minusDays(minus).let { if (it.month != today.month) today else it }
        val confirmed = listOf(
            TransactionEntity(type = TransactionType.INCOME, amount = 3_200_000, categoryId = cat("급여", TransactionType.INCOME), date = day(3), merchant = "회사", paymentMethod = PaymentMethod.BANK),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 12_500, categoryId = cat("식비"), date = today, merchant = "김밥천국", paymentMethod = PaymentMethod.CHECK_CARD),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 5_600, categoryId = cat("카페·간식"), date = today, merchant = "스타벅스", paymentMethod = PaymentMethod.CREDIT_CARD),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 18_000, categoryId = cat("육아"), date = day(1), merchant = "키즈카페", memo = "주말", paymentMethod = PaymentMethod.CREDIT_CARD),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 1_450, categoryId = cat("교통"), date = day(1), merchant = "지하철", paymentMethod = PaymentMethod.CHECK_CARD),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 89_000, categoryId = cat("쇼핑"), date = day(2), merchant = "쿠팡", installmentMonths = 3, paymentMethod = PaymentMethod.CREDIT_CARD),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 64_300, categoryId = cat("생활·마트"), date = day(2), merchant = "이마트", paymentMethod = PaymentMethod.CREDIT_CARD),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 55_000, categoryId = cat("주거·통신"), date = day(3), merchant = "통신요금", paymentMethod = PaymentMethod.BANK),
        )
        confirmed.forEach { transactionDao.insert(it) }
        // 저금이 리포트용 지난 기록: 지난달 같은 기간 지출, 석 달째 나가는 구독
        val subscriptionDay = minOf(today.dayOfMonth, 28)
        (1L..3L).forEach { m ->
            val month = today.minusMonths(m)
            transactionDao.insert(
                TransactionEntity(type = TransactionType.EXPENSE, amount = 13_500, categoryId = cat("문화·여가"), date = month.withDayOfMonth(subscriptionDay), merchant = "넷플릭스", paymentMethod = PaymentMethod.CREDIT_CARD),
            )
        }
        val lastMonth = today.minusMonths(1)
        listOf(
            Triple("식비", 88_000L, "동네식당"),
            Triple("카페·간식", 31_000L, "스타벅스"),
            Triple("생활·마트", 120_000L, "이마트"),
        ).forEach { (category, amount, merchant) ->
            transactionDao.insert(
                TransactionEntity(type = TransactionType.EXPENSE, amount = amount, categoryId = cat(category), date = lastMonth.withDayOfMonth(1), merchant = merchant),
            )
        }
        transactionDao.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE, amount = 23_000, categoryId = cat("식비"), date = today,
                merchant = "배달의민족", source = TransactionSource.NOTIFICATION, status = TransactionStatus.PENDING,
                institution = "신한카드", paymentMethod = PaymentMethod.CREDIT_CARD,
            ),
        )
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$mode/$name.png")
    }

    private fun tab(label: String) {
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    @Test
    fun screens() {
        if (!withData) {
            shot("empty_1_transactions"); tab("통계"); shot("empty_2_stats"); tab("확인"); shot("empty_3_inbox")
            return
        }
        shot("1_transactions")
        tab("통계"); shot("2_stats")
        tab("확인"); shot("3_inbox")
        tab("설정"); compose.onNodeWithText("카테고리 관리").performClick(); shot("4_categories")
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        tab("내역"); compose.onNodeWithContentDescription("내역 추가").performClick(); shot("5_entry")
    }
}

@HiltAndroidTest
class LightScreenshotTest : ScreenshotTestBase("light")

@HiltAndroidTest
class EmptyScreenshotTest : ScreenshotTestBase("light", withData = false)

@HiltAndroidTest
@Config(qualifiers = "+night")
class DarkScreenshotTest : ScreenshotTestBase("dark")

/** 플레이스토어용: 360x640dp, xxhdpi = 1080x1920px (9:16). scripts/make_store_assets.py 가 문구를 얹는다 */
@HiltAndroidTest
@Config(qualifiers = "w360dp-h640dp-xxhdpi")
class StoreLightScreenshotTest : ScreenshotTestBase("store_light")

@HiltAndroidTest
@Config(qualifiers = "w360dp-h640dp-night-xxhdpi")
class StoreDarkScreenshotTest : ScreenshotTestBase("store_dark")

/**
 * 카테고리 편집 창은 따로 띄워 찍는다.
 * Robolectric 에서 다이얼로그 안 입력칸이 폰 크기 화면 설정일 때 idle 이 되지 않아(앱 동작과 무관), Robolectric 기본 화면을 쓴다.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class EditorDialogScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun editor() {
        compose.setContent {
            GagyebuTheme {
                CategoryEditorDialog(
                    title = "카테고리 편집", name = "육아", color = 0xFFBA68C8, emoji = "👶", error = null,
                    onNameChange = {}, onColorChange = {}, onEmojiChange = {}, onSave = {}, onDismiss = {}, onDelete = {},
                )
            }
        }
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/light/4b_category_editor.png")
    }
}

/** 마스코트 표정 3종과 플레이스토어용 512px 아이콘 (store/icon-512.png 로 복사해 쓴다) */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w600dp-h800dp-mdpi")
class MascotScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun moods() {
        compose.setContent {
            GagyebuTheme {
                Row(Modifier.background(Color(0xFFFFF8F3)).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MascotMood.entries.forEach { Mascot(it, size = 160.dp) }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/mascot_moods.png")
    }

    @Test
    fun storeIcon() {
        // mdpi 라서 1dp = 1px. 마스크 없는 정사각형 (플레이스토어가 모서리를 깎는다)
        compose.setContent {
            Box(Modifier.size(512.dp)) {
                Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/icon-512.png")
    }
}

/** 플레이스토어 대표 이미지 (1024x500px). mdpi 라서 1dp = 1px, 1sp = 1px */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1024dp-h500dp-land-mdpi")
class FeatureGraphicTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun featureGraphic() {
        compose.setContent {
            GagyebuTheme(darkTheme = false) {
                Row(
                    Modifier
                        .size(1024.dp, 500.dp)
                        .background(Brush.linearGradient(listOf(Color(0xFFFFE3D8), Color(0xFFFFF4EE), Color(0xFFD4F3E9))))
                        .padding(horizontal = 72.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                ) {
                    Mascot(MascotMood.CHEER, size = 340.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column {
                            Text("저금이", fontFamily = Jua, fontSize = 60.sp, lineHeight = 64.sp, color = Color(0xFFE07A62))
                            Text("가계부", fontFamily = Jua, fontSize = 112.sp, lineHeight = 116.sp, color = Color(0xFF5A2A20))
                        }
                        Text(
                            "결제 알림이 오면\n저금이가 알아서 기록해요",
                            fontFamily = Jua, fontSize = 40.sp, lineHeight = 52.sp, color = Color(0xFF7A4A3E),
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/feature-graphic.png")
    }
}
