package com.example.data

import com.example.data.DefaultSupplierData.toDomain
import com.example.data.DefaultSupplierData.toEntity
import com.example.model.BudgetItem
import com.example.model.SavedQuote
import com.example.model.SupplierWeeklyTable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Tabelas de preços e orçamentos salvos (Room).
 *
 * Os preços NÃO são editados manualmente: a semana avança sozinha e os
 * preços novos vêm do precos.json central (ver [WeeklyPriceUpdater]).
 */
class CableRepository(
    private val priceTableDao: PriceTableDao,
    private val savedQuoteDao: SavedQuoteDao
) {
    val allTables: Flow<List<SupplierWeeklyTable>> = priceTableDao.getAllTables().map { list ->
        list.map { it.toDomain() }
    }

    val activeTable: Flow<SupplierWeeklyTable?> = priceTableDao.getActiveTableFlow().map { entity ->
        entity?.toDomain()
    }

    val savedQuotes: Flow<List<SavedQuote>> = savedQuoteDao.getAllQuotes().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun checkAndSeedDefaults() {
        if (priceTableDao.getCount() == 0) {
            priceTableDao.insertTables(DefaultSupplierData.getDefaultEntities())
        }
    }

    suspend fun setActiveTable(tableId: String) {
        priceTableDao.setActiveTable(tableId)
    }

    suspend fun allTableEntities(): List<PriceTableEntity> = priceTableDao.getAllTablesList()

    suspend fun insertTables(tables: List<PriceTableEntity>) {
        priceTableDao.insertTables(tables)
    }

    suspend fun updateTableEntity(table: PriceTableEntity) {
        priceTableDao.updateTable(table)
    }

    /** Apaga tabelas e orçamentos locais e volta às tabelas de referência. */
    suspend fun clearAllLocalDataAndReseed() {
        priceTableDao.deleteAllTables()
        savedQuoteDao.deleteAllQuotes()
        priceTableDao.insertTables(DefaultSupplierData.getDefaultEntities())
    }

    suspend fun saveQuote(
        clientName: String,
        projectName: String,
        supplierName: String,
        weekRef: String,
        items: List<BudgetItem>,
        discountPercent: Double,
        marginPercent: Double,
        notes: String
    ) {
        val quote = SavedQuote(
            id = UUID.randomUUID().toString(),
            clientName = clientName,
            projectName = projectName,
            createdAt = System.currentTimeMillis(),
            supplierName = supplierName,
            weekRef = weekRef,
            items = items,
            discountPercent = discountPercent,
            marginPercent = marginPercent,
            notes = notes
        )
        savedQuoteDao.insertQuote(quote.toEntity())
    }

    suspend fun deleteQuote(id: String) {
        savedQuoteDao.deleteQuote(id)
    }
}
