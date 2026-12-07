import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

/*
 * 릴리즈 서명 정보 (Spring 의 application-secret.yml 처럼 저장소 밖에 둔다)
 * 1순위: 프로젝트 루트의 keystore.properties (gitignore 됨)
 * 2순위: 환경변수 GAGYEBU_KEYSTORE_FILE / _PASSWORD / GAGYEBU_KEY_ALIAS / GAGYEBU_KEY_PASSWORD (CI 용)
 * 둘 다 없으면 릴리즈는 서명 없이 만들어진다 (빌드는 되지만 업로드·설치 불가).
 */
val releaseSigning: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
    fun value(key: String, env: String) = props.getProperty(key) ?: System.getenv(env)
    val values = mapOf(
        "storeFile" to value("storeFile", "GAGYEBU_KEYSTORE_FILE"),
        "storePassword" to value("storePassword", "GAGYEBU_KEYSTORE_PASSWORD"),
        "keyAlias" to value("keyAlias", "GAGYEBU_KEY_ALIAS"),
        "keyPassword" to value("keyPassword", "GAGYEBU_KEY_PASSWORD"),
    )
    val missing = values.filterValues { it.isNullOrBlank() }.keys
    when {
        missing.isEmpty() -> values.mapValues { it.value!! }
        missing.size == values.size -> null
        else -> throw GradleException("릴리즈 서명 설정에 빠진 값이 있습니다: $missing (keystore.properties 확인)")
    }
}

android {
    namespace = "com.dokkl.gagyebu"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dokkl.gagyebu"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    /*
     * 배포 경로별 빌드
     * - play: 플레이스토어용. 제한 권한(READ_SMS) 없음. 붙여넣기·공유로만 지난 문자를 가져온다.
     * - full: 개인 사용(직접 설치)용. READ_SMS 로 지난 문자를 직접 조회한다.
     * 같은 applicationId 를 써서 데이터가 이어진다 (단, 서명이 같아야 덮어 설치된다).
     */
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
        }
        create("full") {
            dimension = "distribution"
            versionNameSuffix = "-full"
        }
    }

    signingConfigs {
        releaseSigning?.let { s ->
            create("release") {
                // 상대경로는 프로젝트 루트 기준
                storeFile = rootProject.file(s.getValue("storeFile"))
                storePassword = s.getValue("storePassword")
                keyAlias = s.getValue("keyAlias")
                keyPassword = s.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // play·full 모두 같은 업로드 키로 서명한다
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    sourceSets {
        // Room 마이그레이션 테스트(Robolectric)가 내보낸 스키마(JSON)를 앱 assets 에서 읽는다.
        // 디버그 빌드에만 넣어 릴리즈 APK 에는 들어가지 않는다.
        getByName("debug").assets.srcDir("$projectDir/schemas")
    }
    testOptions {
        unitTests {
            // Robolectric 화면 캡처 테스트가 리소스·매니페스트를 읽는다
            isIncludeAndroidResources = true
            all {
                // 화면 캡처는 ./gradlew ... -Pscreenshots 일 때만 파일로 저장한다
                it.systemProperty("roborazzi.test.record", project.hasProperty("screenshots").toString())
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.maxHeapSize = "2g"
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    // Room 스키마 JSON 을 저장해 두면 이후 DB 마이그레이션 검증에 쓸 수 있다 (Flyway 히스토리와 비슷한 역할)
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // 기기 안에서 도는 AI (Gemini Nano). 지원 기기에서만 동작하고, 데이터는 기기 밖으로 나가지 않는다
    implementation(libs.mlkit.genai.prompt)
    // 모델 파일을 직접 불러와 돌리는 실행기 (Gemini Nano 를 지원하지 않는 폰용 실험). 네이티브 라이브러리가 커서 full 빌드에만 넣는다
    "fullImplementation"(libs.litertlm.android)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    testImplementation(libs.junit)

    // 화면 캡처 테스트 (Robolectric + Roborazzi). 기기 없이 JVM 에서 실제 화면을 PNG 로 그린다
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.hilt.android.testing)
    testImplementation(libs.androidx.room.testing)
    kspTest(libs.hilt.compiler)
}
