package ru.moseichuck.spendly.finance.dto

import ru.moseichuck.spendly.finance.entity.CategoryType

data class CategoryResponse(
    val id: Long,
    val name: String,
    val type: CategoryType,
    val color: String
)
