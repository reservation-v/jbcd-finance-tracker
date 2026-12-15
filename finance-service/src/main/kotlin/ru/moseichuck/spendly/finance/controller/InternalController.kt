package ru.moseichuck.spendly.finance.controller

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import ru.moseichuck.spendly.finance.dto.RevisionResponse
import ru.moseichuck.spendly.finance.dto.TransactionPage
import ru.moseichuck.spendly.finance.service.TransactionService

@RestController
@RequestMapping("/internal")
class InternalController(private val service: TransactionService) {

    @GetMapping("/revision")
    fun getRevision(): RevisionResponse = service.getRevision()

    @GetMapping("/transactions")
    fun getTransactions(
        @RequestParam from: String,
        @RequestParam to: String,
        @RequestParam page: Int,
        @RequestParam size: Int
    ): TransactionPage = service.getAll(from, to, page, size)
}
