package ru.moseichuck.spendly.finance.controller

import jakarta.validation.Valid
import org.hibernate.exception.ConstraintViolationException
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import ru.moseichuck.spendly.finance.dto.CategoryResponse
import ru.moseichuck.spendly.finance.dto.CreateCategoryRequest
import ru.moseichuck.spendly.finance.service.CategoryService

@RestController
@RequestMapping("/api/categories")
class CategoryController(private val service: CategoryService) {

    @GetMapping
    fun getAll(): List<CategoryResponse> = service.getAll()

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: CreateCategoryRequest): CategoryResponse =
        service.create(request)

    @ExceptionHandler
    @ResponseStatus(HttpStatus.CONFLICT)
    fun handleDuplicate(exception: ConstraintViolationException) {
        if (exception.constraintName != "categories_type_name_idx") {
            throw exception
        }
    }
}
