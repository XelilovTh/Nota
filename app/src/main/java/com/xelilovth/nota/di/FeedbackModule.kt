package com.xelilovth.nota.di

import com.xelilovth.nota.data.feedback.FeedbackRepositoryImpl
import com.xelilovth.nota.domain.repository.FeedbackRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FeedbackModule {
    @Binds
    @Singleton
    abstract fun bindFeedbackRepository(implementation: FeedbackRepositoryImpl): FeedbackRepository
}
