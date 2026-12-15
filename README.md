# Spendly

**Spendly** - локальный трекер личных финансов

## Что умеет Spendly

- В истории можно вручную добавить доход или расход, найти операции по датам, исправить или удалить запись
- Можно создавать свои категории
- Статистика показывает общий баланс, доходы и расходы за месяц, доли расходов по категориям и график за полгода

## Архитектура

Spendly состоит из двух сервисов на Kotlin и Spring Boot.

- **finance-service** отдаёт веб-интерфейс, хранит операции и категории в postgres и считает баланс
- **analytics-service** строит отчёты для графиков. Общаются с finance-service по http

```mermaid
flowchart TD
    user([Пользователь]) --> ui["Spendly в браузере"]

    finance["finance-service · 8080"]
    analytics["analytics-service · 8081"]

    subgraph data["Хранилища"]
        pg[("PostgreSQL<br/>Операции и категории")]
        redis[("Redis<br/>Готовые отчёты")]
    end

    subgraph monitoring["Мониторинг"]
        grafana["Grafana · 3000"] --> prom["Prometheus · 9090"]
    end

    ui -->|Операции и баланс| finance
    ui -->|Данные для графиков| analytics
    analytics -->|REST · версия и операции| finance
    finance -->|Spring Data JPA| pg
    analytics -->|Кеш на 10 минут| redis
    prom -.->|Метрики| analytics
    prom -.->|Метрики| finance
```

## Технические решения

- **ci/cd** через gh actions. push/pull request запускаются тесты, собираются docker образы и проверяются оба api
- **Тесты** (unit/интеграционные) - junit 5 для операций, баланса и кеша. тесты с postgres и redis через testcontainers
- **docker compose** - весь проект собирается через него. flyway создаёт таблицы и добавляет начальные категории
- **redis** - Добавил кеширование отчётов на 10 минут
- **Отказоустойчивость** - retry и circuit breaker в Resilience4j
- **Мониторинг** - prometheus и grafana. На дашборде видны доступность сервисов, postgres и redis, время ответа, ошибки api и доля попаданий в кеш

## Первый запуск

Нужны JDK 25, Maven 3.9 и docker + docker compose

```bash
cp .env.dev .env
mvn clean verify
docker compose up -d --build
```

- Сам Spendly - `http://localhost:8080`
- Prometheus - `http://localhost:9090/targets` собирает метрики
- Grafana - `http://localhost:3000` показывает доступность сервисов, время ответа, ошибки и попадания в кеш

Остановить проект - `docker compose down` (данные сохраняются)
