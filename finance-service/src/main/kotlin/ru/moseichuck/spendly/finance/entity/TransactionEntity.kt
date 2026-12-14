package ru.moseichuck.spendly.finance.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.LocalDate

@Entity
@Table(name = "transactions")
class TransactionEntity(
    @ManyToOne(optional = false)
    @JoinColumn(name = "category_id")
    var category: CategoryEntity,
    @Column(precision = 15, scale = 2)
    var amount: BigDecimal,
    var transactionDate: LocalDate,
    var description: String?
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}
