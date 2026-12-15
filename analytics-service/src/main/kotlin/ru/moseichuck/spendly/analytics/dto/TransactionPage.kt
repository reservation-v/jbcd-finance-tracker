package ru.moseichuck.spendly.analytics.dto

data class TransactionPage(
    val content: List<Transaction>,
    val totalPages: Int
)
