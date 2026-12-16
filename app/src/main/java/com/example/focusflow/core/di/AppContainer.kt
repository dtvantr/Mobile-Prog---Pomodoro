package com.example.focusflow.core.di

import android.content.Context
import com.example.focusflow.core.data.local.AppDatabase
import com.example.focusflow.core.data.preferences.UserPreferencesRepository
import com.example.focusflow.core.data.repository.FocusFlowRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(appContext)
    }

    val repository: FocusFlowRepository by lazy {
        FocusFlowRepository(database)
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }
}
