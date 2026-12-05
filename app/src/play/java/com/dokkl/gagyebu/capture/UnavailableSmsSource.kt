package com.dokkl.gagyebu.capture

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** play 빌드: 문자 저장소를 읽지 않는다 (READ_SMS 없음). 붙여넣기·공유만 쓸 수 있다. */
object UnavailableSmsSource : SmsSource {
    override val isAvailable: Boolean = false
    override val permission: String? = null
    override suspend fun read(fromMillis: Long, toMillis: Long): List<RawMessage> = emptyList()
}

@Module
@InstallIn(SingletonComponent::class)
object SmsSourceModule {
    @Provides
    fun provideSmsSource(): SmsSource = UnavailableSmsSource
}
