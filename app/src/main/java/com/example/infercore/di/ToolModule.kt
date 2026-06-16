package com.example.infercore.di

import android.content.Context
import com.example.infercore.domain.tools.Tool
import com.example.infercore.domain.tools.ToolRegistry
import com.example.infercore.tools.DefaultToolRegistry
import com.example.infercore.tools.IntentTool
import com.example.infercore.tools.deviceIntentTools
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ToolModule {

    @Binds
    @Singleton
    abstract fun bindToolRegistry(impl: DefaultToolRegistry): ToolRegistry

    companion object {
        @Provides
        @ElementsIntoSet
        fun provideIntentTools(@ApplicationContext context: Context): Set<Tool> =
            deviceIntentTools.map { IntentTool(context, it) }.toSet()
    }
}
