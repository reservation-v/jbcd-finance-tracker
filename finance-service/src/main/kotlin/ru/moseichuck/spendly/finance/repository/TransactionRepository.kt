package ru.moseichuck.spendly.finance.repository

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import ru.moseichuck.spendly.finance.entity.TransactionEntity
import java.time.LocalDate

interface TransactionRepository : JpaRepository<TransactionEntity, Long> {

    @EntityGraph(attributePaths = ["category"])
    fun findByTransactionDateBetween(from: LocalDate, to: LocalDate, pageable: Pageable): Page<TransactionEntity>
}
