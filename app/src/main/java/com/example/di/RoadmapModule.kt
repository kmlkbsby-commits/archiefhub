package com.example.di

import com.example.data.education.DefaultEducationRepository
import com.example.data.education.DefaultInstitutionalAccountRepository
import com.example.data.map.DefaultArchiveMapRepository
import com.example.data.media.AndroidMediaPlayerEngine
import com.example.data.media.DefaultMediaArchiveRepository
import com.example.data.media.UnconfiguredAsrTranscriptionService
import com.example.data.media.UnconfiguredHtrTranscriptionService
import com.example.domain.education.EducationRepository
import com.example.domain.education.InstitutionalAccountRepository
import com.example.domain.map.ArchiveMapRepository
import com.example.domain.media.ArchivalMediaPlayerEngine
import com.example.domain.media.AsrTranscriptionService
import com.example.domain.media.HtrTranscriptionService
import com.example.domain.media.MediaArchiveRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RoadmapModule {

    @Binds
    @Singleton
    abstract fun bindArchivalMediaPlayerEngine(
        impl: AndroidMediaPlayerEngine
    ): ArchivalMediaPlayerEngine

    @Binds
    @Singleton
    abstract fun bindAsrTranscriptionService(
        impl: UnconfiguredAsrTranscriptionService
    ): AsrTranscriptionService

    @Binds
    @Singleton
    abstract fun bindHtrTranscriptionService(
        impl: UnconfiguredHtrTranscriptionService
    ): HtrTranscriptionService

    @Binds
    @Singleton
    abstract fun bindMediaArchiveRepository(
        impl: DefaultMediaArchiveRepository
    ): MediaArchiveRepository

    @Binds
    @Singleton
    abstract fun bindInstitutionalAccountRepository(
        impl: DefaultInstitutionalAccountRepository
    ): InstitutionalAccountRepository

    @Binds
    @Singleton
    abstract fun bindEducationRepository(
        impl: DefaultEducationRepository
    ): EducationRepository

    @Binds
    @Singleton
    abstract fun bindArchiveMapRepository(
        impl: DefaultArchiveMapRepository
    ): ArchiveMapRepository
}
