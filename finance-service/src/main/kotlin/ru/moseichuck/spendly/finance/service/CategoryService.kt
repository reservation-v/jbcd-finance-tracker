package ru.moseichuck.spendly.finance.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.moseichuck.spendly.finance.dto.CategoryResponse
import ru.moseichuck.spendly.finance.dto.CreateCategoryRequest
import ru.moseichuck.spendly.finance.entity.CategoryEntity
import ru.moseichuck.spendly.finance.repository.CategoryRepository

@Service
class CategoryService(private val repository: CategoryRepository) {

    @Transactional(readOnly = true)
    fun getAll(): List<CategoryResponse> =
        repository.findAllByOrderByIdAsc().map { it.toResponse() }

    @Transactional
    fun create(request: CreateCategoryRequest): CategoryResponse {
        val category = CategoryEntity(request.name, request.type, request.color)
        return repository.save(category).toResponse()
    }

    private fun CategoryEntity.toResponse() = CategoryResponse(id, name, type, color)
}
