package com.xelilovth.nota.di

import com.xelilovth.nota.data.charts.DeezerChartRepository
import com.xelilovth.nota.domain.repository.ChartRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ChartModule {
    @Binds
    @Singleton
    abstract fun bindChartRepository(implementation: DeezerChartRepository): ChartRepository
}
