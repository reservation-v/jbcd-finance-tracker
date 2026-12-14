package ru.moseichuck.spendly.finance.dto

import jakarta.validation.constraints.Pattern
import ru.moseichuck.spendly.finance.entity.CategoryType

class CreateCategoryRequest(
    name: String,
    val type: CategoryType,
    @field:Pattern(regexp = "#[0-9A-Fa-f]{6}")
    val color: String
) {
    @field:Pattern(regexp = """[^\p{Cc}]{1,50}""")
    val name = name.trim()
}
