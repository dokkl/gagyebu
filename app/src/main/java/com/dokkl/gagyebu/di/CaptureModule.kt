package com.dokkl.gagyebu.di

import com.dokkl.gagyebu.capture.KoreanPaymentParser
import com.dokkl.gagyebu.capture.PaymentParser
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class CaptureModule {
    @Binds
    abstract fun bindPaymentParser(impl: KoreanPaymentParser): PaymentParser
}
