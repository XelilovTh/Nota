package com.xelilovth.nota.di

import com.xelilovth.nota.data.usage.UsageRepositoryImpl
import com.xelilovth.nota.domain.repository.UsageRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class UsageModule {
    @Binds
    @Singleton
    abstract fun bindUsageRepository(implementation: UsageRepositoryImpl): UsageRepository
}
