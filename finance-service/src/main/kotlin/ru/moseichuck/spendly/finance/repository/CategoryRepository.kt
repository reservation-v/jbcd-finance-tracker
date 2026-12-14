package ru.moseichuck.spendly.finance.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.moseichuck.spendly.finance.entity.CategoryEntity

interface CategoryRepository : JpaRepository<CategoryEntity, Long> {
    fun findAllByOrderByIdAsc(): List<CategoryEntity>
}
