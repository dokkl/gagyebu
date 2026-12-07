package com.dokkl.gagyebu.ai

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** play 빌드: 모델 파일 실행기를 넣지 않는다 (앱 크기). 시스템의 Gemini Nano 만 쓴다 */
object NoLocalModel : LocalModel {
    override val isSupported: Boolean = false
    override fun modelName(): String? = null
    override fun delete() = Unit
    override suspend fun generate(prompt: String): String? = null
}

@Module
@InstallIn(SingletonComponent::class)
object LocalModelModule {
    @Provides
    fun provideLocalModel(): LocalModel = NoLocalModel
}
