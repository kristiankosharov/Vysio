package com.vysio.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.vysio.data.cost.DataStoreSpendStore
import com.vysio.data.cost.SpendStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Today's AI spend, in its own DataStore file. A singleton: two DataStores on one file throw. */
@Module
@InstallIn(SingletonComponent::class)
abstract class CostModule {
    @Binds abstract fun spend(impl: DataStoreSpendStore): SpendStore

    companion object {
        @Provides @Singleton
        fun spendData(@ApplicationContext context: Context): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }) {
                context.preferencesDataStoreFile("spend")
            }
    }
}
