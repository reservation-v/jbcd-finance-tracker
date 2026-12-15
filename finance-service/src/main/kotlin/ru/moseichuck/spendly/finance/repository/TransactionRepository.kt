package ru.moseichuck.spendly.finance.repository

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import ru.moseichuck.spendly.finance.entity.TransactionEntity
import java.time.LocalDate

interface TransactionRepository : JpaRepository<TransactionEntity, Long> {

    @Query(value = "SELECT revision FROM transaction_revision WHERE id = 1", nativeQuery = true)
    fun getRevision(): Long

    @Modifying
    @Query(value = "UPDATE transaction_revision SET revision = revision + 1 WHERE id = 1", nativeQuery = true)
    fun incrementRevision()

    @EntityGraph(attributePaths = ["category"])
    fun findByTransactionDateBetween(from: LocalDate, to: LocalDate, pageable: Pageable): Page<TransactionEntity>

    @Query("""
        select c.type as type, sum(t.amount) as total,
               sum(case when t.transactionDate between :startDate and :endDate then t.amount else 0 end) as monthly
        from TransactionEntity t join t.category c
        group by c.type
    """)
    fun getTotals(startDate: LocalDate, endDate: LocalDate): List<TransactionTotals>
}
