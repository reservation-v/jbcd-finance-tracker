package ru.moseichuck.spendly.analytics.controller

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import ru.moseichuck.spendly.analytics.dto.CategoryExpense
import ru.moseichuck.spendly.analytics.dto.MonthlyTotals
import ru.moseichuck.spendly.analytics.service.AnalyticsService
import java.time.YearMonth

@RestController
@RequestMapping("/api/analytics")
class AnalyticsController(private val service: AnalyticsService) {

    @GetMapping("/categories")
    fun getCategoryExpenses(@RequestParam month: YearMonth): List<CategoryExpense> =
        service.getCategoryExpenses(month)

    @GetMapping("/monthly")
    fun getMonthlyTotals(@RequestParam month: YearMonth): List<MonthlyTotals> =
        service.getMonthlyTotals(month)
}
