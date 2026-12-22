package com.debtledger.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded

data class PartyWithBalance(
    @Embedded val party: Party,
    @ColumnInfo(name = "account_no") val accountNo: Long,
    val balance: Double,
    @ColumnInfo(name = "last_tx_at") val lastTxAt: Long?,
)

data class TransactionWithParty(
    @Embedded val tx: LedgerTransaction,
    @ColumnInfo(name = "party_name") val partyName: String,
    @ColumnInfo(name = "party_type") val partyType: PartyType,
)

data class StatsTotals(val debit: Double, val credit: Double, @ColumnInfo(name = "cnt") val count: Int)

data class MonthlyRow(val month: String, val debit: Double, val credit: Double)

data class ItemRow(val item: String, val total: Double, @ColumnInfo(name = "cnt") val count: Int)

data class TypeBalance(@ColumnInfo(name = "party_type") val partyType: PartyType, val balance: Double)

data class TypeCurrencyBalance(
    @ColumnInfo(name = "party_type") val partyType: PartyType,
    val currency: String,
    val balance: Double,
)
