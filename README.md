# FastFood Network

Курсовой проект по предметно-ориентированному проектированию: одно веб-приложение с двумя независимыми реализациями предметной области — **слоистой** и **гексагональной**.

- Java 21, Spring Boot 4.1.0, Maven Wrapper
- Thymeleaf (server-side UI)
- PostgreSQL 17 + Flyway — операционные данные
- ClickHouse 25.8 LTS — аналитический отчёт по выданным заказам
- Testcontainers, ArchUnit

Полный план и схема данных: [plan.md](plan.md).

## Статус

Выполнен этап **M0 — каркас**:

- настроены зависимости, профили и конфигурация PostgreSQL/ClickHouse;
- Flyway создаёт операционную схему и справочные данные;
- идемпотентный инициализатор создаёт таблицу `completed_order_facts` в ClickHouse;
- работают общие страницы, переключатель архитектур и каркас обоих срезов;
- `/report/completed-orders` читает ClickHouse; очередь outbox отображается из PostgreSQL;
- профиль `demo` добавляет стартовые партии и одно уведомление о дефиците;
- настроены ArchUnit-правила изоляции срезов и интеграционные тесты с Testcontainers.

Бизнес-сценарии контекстов Purchasing, Inventory и Orders, автоматическая доставка outbox и кнопка повторной отправки появятся на этапах M1–M3.

## Запуск через Docker Compose

Требуется запущенный Docker Desktop (или другой Docker Engine с Compose).

```bash
docker compose up -d --build
```

Приложение: <http://localhost:8080>

Compose поднимает три сервиса:

| Сервис | Адрес | Назначение |
|---|---|---|
| `app` | <http://localhost:8080> | веб-приложение, профиль `demo` |
| `postgres` | `localhost:5432`, БД/пользователь/пароль `fastfood` | операционные данные |
| `clickhouse` | <http://localhost:8123>, БД/пользователь/пароль `fastfood` | аналитические факты |

Остановить и удалить контейнеры (данные останутся в volume):

```bash
docker compose down
```

Полностью очистить демо-данные:

```bash
docker compose down -v
```

## Локальный запуск для разработки

1. Запустите только базы данных:

   ```bash
   docker compose up -d postgres clickhouse
   ```

2. Запустите приложение (Windows: `mvnw.cmd`):

   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
   ```

   Без профиля `demo` справочники из Flyway будут доступны, а стартовых партий не будет.

3. Откройте <http://localhost:8080>.

### Переменные окружения

| Переменная | Значение по умолчанию | Назначение |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | — | `demo` включает стартовые складские данные |
| `DB_URL` | `jdbc:postgresql://localhost:5432/fastfood` | PostgreSQL JDBC URL |
| `DB_USER` / `DB_PASSWORD` | `fastfood` / `fastfood` | доступ к PostgreSQL |
| `CLICKHOUSE_URL` | `jdbc:ch://localhost:8123/fastfood` | ClickHouse JDBC URL |
| `CLICKHOUSE_USER` / `CLICKHOUSE_PASSWORD` | `fastfood` / `fastfood` | доступ к ClickHouse |
| `RESTAURANT_TIMEZONE` | `Europe/Moscow` | часовой пояс ресторана для дат и периода отчёта |
| `RESTAURANT_CURRENCY` | `RUB` | валюта сумм |
| `ANALYTICS_RELAY_ENABLED` | `true` | резерв для фоновой доставки outbox (M3) |
| `SERVER_PORT` | `8080` | порт приложения |

## Адреса и переключение архитектур

| Адрес | Назначение |
|---|---|
| `/` | стартовая страница и выбор архитектуры |
| `/layered` | обзор слоистой реализации |
| `/hexagonal` | обзор гексагональной реализации |
| `/layered/{section}`, `/hexagonal/{section}` | разделы `inventory`, `purchasing`, `orders`, `kitchen` |
| `/report/completed-orders` | общий отчёт по выданным заказам из ClickHouse |

На страницах разделов в шапке доступна кнопка «Переключить на …»: она заменяет первый сегмент URL и сохраняет остальной путь и query-параметры. Обе реализации используют одну схему PostgreSQL, поэтому переключение не меняет данные.

## Базы данных

- **PostgreSQL.** Flyway-миграции: `src/main/resources/db/migration/V1__schema.sql` (схема), `V2__reference_data.sql` (поставщики, продукты, меню). Hibernate работает в режиме `validate`.
- **ClickHouse.** DDL: `src/main/resources/db/clickhouse/V1__completed_order_facts.sql`. Выполняется идемпотентно при старте приложения. Если ClickHouse недоступен, приложение продолжает работать, а отчёт показывает предупреждение.
- **Демо-данные.** Профиль `demo` создаёт пять партий с движениями поступления и уведомление о дефиците картофеля. В тестах профиль не используется.
- **Отчёт.** Сумма в отчёте — сумма выданных заказов, не выручка: оплата в модели не учитывается. Период задаётся датами ресторана включительно и переводится в UTC-интервал. Повторная доставка факта не удваивает показатели за счёт `ReplacingMergeTree` и `FINAL`.

## Тесты

```bash
# Быстрые тесты без Docker: ArchUnit и unit-тесты
./mvnw test

# Все тесты, включая интеграционные с Testcontainers (нужен Docker)
./mvnw verify
```

Интеграционные тесты (`*IT`) поднимают `postgres:17-alpine` и `clickhouse/clickhouse-server:25.8.33-alpine`, применяют Flyway и проверяют каркас UI, переключение архитектур, отчёт и инициализацию ClickHouse.

## Структура кода

```text
src/main/java/edu/ddd/cp
├─ layered/                         # слоистая реализация (web → application → infrastructure → domain)
├─ hexagonal/                       # гексагональная реализация (domain, application/ports, adapters)
├─ shared/
│  ├─ kernel/                       # RestaurantCalendar и общие типы ядра
│  ├─ ui/                           # перечисление разделов, общие view-модели
│  ├─ web/                          # общий каркас страниц, переключатель архитектур, отчёт
│  ├─ analytics/                    # ClickHouse-шлюз, инициализатор схемы, отчёт, статус outbox
│  └─ demo/                         # демо-данные профиля demo
└─ config/                          # properties, Clock, RestaurantCalendar
```

Правила изоляции: `layered` и `hexagonal` не зависят друг от друга, `shared` не зависит от срезов. Это проверяется `ArchitectureRulesTest`.
