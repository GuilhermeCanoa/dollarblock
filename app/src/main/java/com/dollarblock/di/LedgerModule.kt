package com.dollarblock.di

import com.dollarblock.data.local.db.DollarBlockDatabase
import com.dollarblock.data.local.db.dao.LedgerDao
import com.dollarblock.data.repository.LedgerRepositoryImpl
import com.dollarblock.domain.repository.LedgerRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** DI do livro-razão (E28): DAO + repositório. */
@Module
@InstallIn(SingletonComponent::class)
abstract class LedgerModule {

    @Binds
    @Singleton
    abstract fun bindLedgerRepository(impl: LedgerRepositoryImpl): LedgerRepository

    companion object {
        @Provides
        fun provideLedgerDao(database: DollarBlockDatabase): LedgerDao = database.ledgerDao()
    }
}
