package ru.moseichuck.spendly.analytics.dto

data class Category(
    val id: Long,
    val name: String,
    val type: CategoryType,
    val color: String
)
