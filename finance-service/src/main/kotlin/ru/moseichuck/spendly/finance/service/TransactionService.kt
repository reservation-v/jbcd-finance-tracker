package ru.moseichuck.spendly.finance.service

import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import ru.moseichuck.spendly.finance.dto.RevisionResponse
import ru.moseichuck.spendly.finance.dto.TransactionPage
import ru.moseichuck.spendly.finance.dto.TransactionRequest
import ru.moseichuck.spendly.finance.dto.TransactionResponse
import ru.moseichuck.spendly.finance.entity.TransactionEntity
import ru.moseichuck.spendly.finance.repository.CategoryRepository
import ru.moseichuck.spendly.finance.repository.TransactionRepository
import java.time.LocalDate
import java.time.format.DateTimeParseException

@Service
class TransactionService(
    private val repository: TransactionRepository,
    private val categories: CategoryRepository
) {

    @Transactional(readOnly = true)
    fun getRevision() = RevisionResponse(repository.getRevision())

    @Transactional(readOnly = true)
    fun getAll(from: String, to: String, page: Int, size: Int): TransactionPage {
        val start = parseDate(from)
        val end = parseDate(to)
        if (start > end || page < 0 || size !in 1..100 || page.toLong() * size > Int.MAX_VALUE) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        }
        val pageable = PageRequest.of(page, size, Sort.Direction.DESC, "transactionDate", "id")
        val result = repository.findByTransactionDateBetween(start, end, pageable)
        return TransactionPage(
            result.content.map { it.toResponse() }, page, size, result.totalElements, result.totalPages
        )
    }

    @Transactional(readOnly = true)
    fun getById(id: Long): TransactionResponse = findTransaction(id).toResponse()

    @Transactional
    fun create(request: TransactionRequest): TransactionResponse {
        val transaction = TransactionEntity(
            findCategory(request.categoryId), request.amount, parseDate(request.transactionDate), request.description
        )
        val saved = repository.save(transaction)
        repository.incrementRevision()
        return saved.toResponse()
    }

    @Transactional
    fun update(id: Long, request: TransactionRequest): TransactionResponse {
        val transaction = findTransaction(id)
        transaction.category = findCategory(request.categoryId)
        transaction.amount = request.amount
        transaction.transactionDate = parseDate(request.transactionDate)
        transaction.description = request.description
        repository.incrementRevision()
        return transaction.toResponse()
    }

    @Transactional
    fun delete(id: Long) {
        repository.delete(findTransaction(id))
        repository.incrementRevision()
    }

    private fun parseDate(value: String): LocalDate {
        val date = try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        }
        if (date.year !in 1..9999) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        return date
    }

    private fun findTransaction(id: Long) =
        repository.findByIdOrNull(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)

    private fun findCategory(id: Long) =
        categories.findByIdOrNull(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)

    private fun TransactionEntity.toResponse() =
        TransactionResponse(id, category.toResponse(), amount, transactionDate, description)
}
