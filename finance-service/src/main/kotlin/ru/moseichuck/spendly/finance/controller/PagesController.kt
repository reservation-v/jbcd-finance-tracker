package ru.moseichuck.spendly.finance.controller

import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class PagesController : WebMvcConfigurer {

    override fun addViewControllers(registry: ViewControllerRegistry) {
        registry.addViewController("/").setViewName("forward:/pages/index.html")
        registry.addViewController("/history").setViewName("forward:/pages/history.html")
        registry.addViewController("/categories").setViewName("forward:/pages/categories.html")

        registry.addRedirectViewController("/index.html", "/").setKeepQueryParams(true)
        registry.addRedirectViewController("/history.html", "/history").setKeepQueryParams(true)
        registry.addRedirectViewController("/categories.html", "/categories").setKeepQueryParams(true)
    }
}
