package com.dokkl.gagyebu.ai

import javax.inject.Inject
import javax.inject.Singleton

/**
 * 사용자가 직접 넣은 모델 파일(.litertlm)을 앱 안에서 돌린다. Gemini Nano 를 지원하지 않는 폰을 위한 실험 기능.
 * full 빌드에만 실제 구현(LiteRT-LM)이 있고, play 빌드는 [isSupported] = false.
 */
interface LocalModel {
    /** 이 빌드에 실행기가 들어 있는지 */
    val isSupported: Boolean

    /** 불러온 모델 파일 이름. 없으면 null */
    fun modelName(): String?

    /** 불러온 모델 파일 크기(바이트). 없으면 0 */
    fun modelSize(): Long = 0

    /** 마지막 실행이 실패한 까닭 (화면에 보여 줄 진단용). 성공했으면 null */
    fun lastError(): String? = null

    /** 모델 파일을 지운다 */
    fun delete()

    /** [prompt] 에 대한 답. 모델이 없거나 실패하면 null */
    suspend fun generate(prompt: String): String?
}

/** 모델 파일을 두는 곳 (앱 전용 저장공간, 다른 앱은 읽을 수 없다) */
object LocalModelFiles {
    const val DIR = "ai-model"
    const val SUFFIX = ".litertlm"
}

/**
 * 쓸 수 있는 기기 안 AI 를 고른다: 사용자가 넣은 모델 파일이 있으면 그것, 없으면 시스템의 Gemini Nano.
 */
@Singleton
class CompositeAi(
    private val local: LocalModel,
    private val nano: OnDeviceAi,
) : OnDeviceAi {
    @Inject constructor(local: LocalModel, nano: GeminiNanoAi) : this(local, nano as OnDeviceAi)

    private fun useLocal(): Boolean = local.isSupported && local.modelName() != null

    override suspend fun status(): AiStatus = if (useLocal()) AiStatus.AVAILABLE else nano.status()

    override suspend fun download(): Boolean = nano.download()

    override suspend fun generate(prompt: String): String? = if (useLocal()) local.generate(prompt) else nano.generate(prompt)
}
