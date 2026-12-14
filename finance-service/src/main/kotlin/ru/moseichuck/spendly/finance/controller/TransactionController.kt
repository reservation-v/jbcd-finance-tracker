package ru.moseichuck.spendly.finance.controller

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import ru.moseichuck.spendly.finance.dto.TransactionPage
import ru.moseichuck.spendly.finance.dto.TransactionRequest
import ru.moseichuck.spendly.finance.dto.TransactionResponse
import ru.moseichuck.spendly.finance.service.TransactionService

@RestController
@RequestMapping("/api/transactions")
class TransactionController(private val service: TransactionService) {

    @GetMapping
    fun getAll(
        @RequestParam(defaultValue = "0001-01-01") from: String,
        @RequestParam(defaultValue = "9999-12-31") to: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): TransactionPage = service.getAll(from, to, page, size)

    @GetMapping("/{id}")
    fun getById(@PathVariable id: Long): TransactionResponse = service.getById(id)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: TransactionRequest): TransactionResponse =
        service.create(request)

    @PutMapping("/{id}")
    fun update(@PathVariable id: Long, @Valid @RequestBody request: TransactionRequest): TransactionResponse =
        service.update(id, request)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long) = service.delete(id)
}
