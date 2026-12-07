buildscript {
    dependencies {
        // AGP 9 내장 Kotlin 이 쓰는 KGP 버전을 고정한다 (지정하지 않으면 AGP 기본값 2.2.10)
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
