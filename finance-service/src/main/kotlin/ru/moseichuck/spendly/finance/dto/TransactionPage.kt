package ru.moseichuck.spendly.finance.dto

data class TransactionPage(
    val content: List<TransactionResponse>,
    val number: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int
)
