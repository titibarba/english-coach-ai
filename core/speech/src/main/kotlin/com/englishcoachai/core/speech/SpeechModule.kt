package com.englishcoachai.core.speech

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class SpeechModule {
    @Binds abstract fun engine(impl: AndroidSpeechEngine): SpeechEngine
}
