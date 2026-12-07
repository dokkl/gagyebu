package com.dokkl.gagyebu.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

enum class AiStatus {
    /** 이 기기는 지원하지 않는다 */
    UNAVAILABLE,
    /** 모델을 내려받으면 쓸 수 있다 */
    DOWNLOADABLE,
    DOWNLOADING,
    AVAILABLE,
}

/**
 * 기기 안에서 도는 언어 모델. 입력한 글자는 기기 밖으로 나가지 않는다.
 * 지원하지 않는 기기가 많으므로 모든 호출은 실패할 수 있고, 실패하면 null/false 를 돌려준다 (앱은 AI 없이도 그대로 동작해야 한다).
 */
interface OnDeviceAi {
    suspend fun status(): AiStatus

    /** 모델 내려받기. 끝날 때까지 기다린다. 받는 일은 Android 시스템(AICore)이 한다. */
    suspend fun download(): Boolean

    /** [prompt] 에 대한 답. 쓸 수 없거나 실패·시간 초과면 null */
    suspend fun generate(prompt: String): String?
}

/** ML Kit GenAI Prompt API (Gemini Nano, Android AICore) */
@Singleton
class GeminiNanoAi @Inject constructor() : OnDeviceAi {
    // 지원하지 않는 기기에서 클라이언트 생성 자체가 실패할 수 있어 처음 쓸 때 만든다
    private val model: GenerativeModel? by lazy { runCatching { Generation.getClient() }.getOrNull() }

    override suspend fun status(): AiStatus = runCatching {
        when (model?.checkStatus()) {
            FeatureStatus.AVAILABLE -> AiStatus.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> AiStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> AiStatus.DOWNLOADING
            else -> AiStatus.UNAVAILABLE
        }
    }.getOrDefault(AiStatus.UNAVAILABLE)

    override suspend fun download(): Boolean = runCatching {
        var ok = false
        model?.download()?.collect { status ->
            if (status is DownloadStatus.DownloadCompleted) ok = true
        }
        ok || status() == AiStatus.AVAILABLE
    }.getOrDefault(false)

    override suspend fun generate(prompt: String): String? = runCatching {
        val m = model ?: return null
        withTimeoutOrNull(TIMEOUT_MS) {
            // 분류·추출은 창의성이 필요 없다: 낮은 온도로 같은 입력에 같은 답이 나오게 한다
            m.generateContent(generateContentRequest(TextPart(prompt)) { temperature = 0.1f; topK = 5 })
                .candidates.firstOrNull()?.text
        }
    }.getOrNull()

    private companion object {
        const val TIMEOUT_MS = 20_000L
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    @Binds
    abstract fun bindOnDeviceAi(impl: GeminiNanoAi): OnDeviceAi
}
