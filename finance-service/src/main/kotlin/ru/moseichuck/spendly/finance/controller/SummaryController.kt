package ru.moseichuck.spendly.finance.controller

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import ru.moseichuck.spendly.finance.dto.SummaryResponse
import ru.moseichuck.spendly.finance.service.SummaryService
import java.time.YearMonth

@RestController
class SummaryController(private val service: SummaryService) {

    @GetMapping("/api/summary")
    fun getSummary(@RequestParam month: YearMonth): SummaryResponse = service.getSummary(month)
}
