# FastFood Network

Учебный проект по предметно-ориентированному проектированию: одно Spring Boot-приложение с двумя независимыми реализациями предметной области — **слоистой** и **гексагональной**.

- Java 21, Spring Boot 4.1.0, Maven Wrapper
- Thymeleaf (server-side UI)
- PostgreSQL 17 + Flyway — операционные данные
- ClickHouse 25.8 LTS — аналитическая витрина по выданным заказам
- Testcontainers, ArchUnit

Статус: этапы **M0–M4** выполнены, MVP готов к демонстрации. Подробный план и принятые решения — в [plan.md](plan.md).

## Что реализовано

| Область | Возможности |
|---|---|
| Purchasing | Черновик заказа поставщику, строки, отправка, подтверждение/отказ до отгрузки, отгрузка, прибытие, построчная приёмка с оприходованием или возвратом, идемпотентная повторная приёмка |
| Inventory | Партии и сроки годности, оприходование, расход по FEFO, списание просрочки, инвентаризация со снимком и версией запаса, уведомления о критическом запасе и решения менеджера |
| Orders | Черновик, изменение состава, фиксация снимков названия/цены при передаче на кухню, приготовление, готовность по позициям, выдача, допустимая и запрещённая отмена |
| Аналитика | Transactional Outbox в PostgreSQL, relay с `FOR UPDATE SKIP LOCKED` и backoff, доставка в ClickHouse, отчёт по выданным заказам, повторная обработка и восстановление после сбоя |

Обе архитектуры работают с одной схемой PostgreSQL и одним набором данных. Заказ или поставка, созданные в одном режиме, продолжают обрабатываться в другом после переключения в шапке страницы.

## Запуск через Docker Compose

Требуется Docker Desktop (или Docker Engine с Compose).

```bash
docker compose up -d --build
```

Приложение: <http://localhost:8080>

| Сервис | Адрес | Назначение |
|---|---|---|
| `app` | <http://localhost:8080> | Веб-приложение, профиль `demo` |
| `postgres` | `localhost:5432`, логин/пароль/БД `fastfood` | Операционная база |
| `clickhouse` | <http://localhost:8123>, логин/пароль/БД `fastfood` | Аналитическая витрина |

Остановить без удаления данных (данные в volume):

```bash
docker compose down
```

Полный сброс локальных данных:

```bash
docker compose down -v
```

## Локальная разработка

1. Поднимите только инфраструктуру:

   ```bash
   docker compose up -d postgres clickhouse
   ```

2. Запустите приложение (Windows: `mvnw.cmd`):

   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
   ```

   Профиль `demo` срабатывает после Flyway и создаёт демонстрационные партии и одно открытое уведомление о дефиците. В тестах профиль `demo` не используется.

3. Откройте <http://localhost:8080>.

### Переменные окружения

| Переменная | По умолчанию | Назначение |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | — | `demo` включает демонстрационные складские данные |
| `DB_URL` | `jdbc:postgresql://localhost:5432/fastfood` | PostgreSQL JDBC URL |
| `DB_USER` / `DB_PASSWORD` | `fastfood` / `fastfood` | Доступ к PostgreSQL |
| `CLICKHOUSE_URL` | `jdbc:ch://localhost:8123/fastfood` | ClickHouse JDBC URL |
| `CLICKHOUSE_USER` / `CLICKHOUSE_PASSWORD` | `fastfood` / `fastfood` | Доступ к ClickHouse |
| `RESTAURANT_TIMEZONE` | `Europe/Moscow` | Часовой пояс ресторана для дат и границ периода |
| `RESTAURANT_CURRENCY` | `RUB` | Валюта отчёта |
| `ANALYTICS_RELAY_ENABLED` | `true` | Планировщик relay outbox |
| `SERVER_PORT` | `8080` | Порт приложения |

## Маршруты UI

| Маршрут | Назначение |
|---|---|
| `/` | Стартовая страница с выбором архитектуры |
| `/layered` | Обзор слоистой реализации |
| `/hexagonal` | Обзор гексагональной реализации |
| `/layered/{section}`, `/hexagonal/{section}` | Разделы `inventory`, `purchasing`, `orders`, `kitchen` |
| `/report/completed-orders` | Общий отчёт по выданным заказам из ClickHouse + состояние outbox |

На страницах разделов в шапке есть переключатель «Слоистая | Гексагональная»: он заменяет первый сегмент URL, сохраняя путь раздела и query-параметры. URL — единственный источник истины; данные при переключении не копируются и не сбрасываются.

## Сценарии демонстрации

### Склад (Inventory)

Маршрут: `/layered/inventory` или `/hexagonal/inventory`.

1. Оформить поступление партии с сроком годности — партия, движение `RECEIPT`, версия запаса и при необходимости уведомление о дефиците.
2. Списать расход по FEFO — списание идёт по ближайшему сроку годности; расход сверх доступного остатка отклоняется без частичных изменений.
3. Нажать «Списать просроченные партии» — повторный запуск не создаёт новых движений.
4. Начать инвентаризацию, изменить остаток другой операцией и провести инвентаризацию — устаревшая корректировка отклоняется со статусом `STALE`.
5. В открытом уведомлении выбрать «Создать черновик закупки» (появится черновик с предзаполненной строкой) или «Отложить» с обязательным комментарием.

### Закупки (Purchasing)

Маршрут: `/layered/purchasing` или `/hexagonal/purchasing`.

1. Создать черновик заказа поставщику и добавить строки. Пустой черновик отправить нельзя.
2. Отправить поставщику → подтвердить → отгрузить → зарегистрировать прибытие. После отправки состав заморожен; отказ поставщика доступен только до отгрузки.
3. На статусе `ARRIVED` заполнить решение по каждой строке: для принятой указать срок годности, для отклонённой — причину возврата. Принятые строки создают партии в Inventory в той же транзакции, отклонённые не увеличивают запас.
4. Повторная отправка той же приёмки идемпотентна; изменение решения уже проверенной строки отклоняется.

### Заказы и кухня (Orders / Kitchen)

Маршруты: `/layered/orders`, `/layered/kitchen` (аналогично для `/hexagonal`).

1. Создать черновик заказа, добавить, изменить или удалить позиции.
2. Передать на кухню — фиксируются название, цена и сумма; пустой черновик передать нельзя.
3. На кухонной доске начать приготовление, отмечать готовность позиций по одной. После начала приготовления отмена запрещена; при готовности всех позиций заказ автоматически становится `READY`.
4. Выдать заказ — заказ переходит в `COMPLETED` и в той же транзакции пишется событие `CustomerOrderCompleted` в `analytics_outbox`. Повторная выдача не создаёт второе событие.

### Аналитика, сбой и восстановление

Маршрут: `/report/completed-orders`.

- Relay раз в секунду забирает pending-события через `FOR UPDATE SKIP LOCKED`, вставляет факт в ClickHouse и отмечает событие обработанным. При ошибке сохраняются `attempts`, `last_error` и `next_attempt_at` с задержкой 1 → 2 → 4 → … до 10 с.
- Если ClickHouse недоступен, приложение и операционные сценарии продолжают работать, а отчёт показывает ошибку доступности (без подмены данных из PostgreSQL) и число ожидающих событий в outbox.
- После восстановления ClickHouse помогает кнопка **«Повторить сейчас»** (или плановый relay): события досылаются, отчёт обновляется.
- Повторная вставка того же события (сбой между вставкой в ClickHouse и отметкой в PostgreSQL) не удваивает показатели благодаря `ReplacingMergeTree` и `FINAL` по `order_id`.
- Границы периода задаются локальными датами ресторана включительно и переводятся в UTC-интервал; отменённые заказы в отчёт не попадают.

## Архитектуры и паттерны

```text
edu.ddd.cp
├─ layered/                         # web → application → infrastructure → domain
├─ hexagonal/                       # domain ← application (ports) ← adapters in/out
├─ shared/
│  ├─ kernel/                       # RestaurantCalendar, Quantity, BusinessRuleException
│  ├─ ui/                           # общие view-модели и разделы
│  ├─ web/                          # общий каркас страниц, переключатель, отчёт
│  ├─ analytics/                    # outbox writer, relay, ClickHouse gateway, отчёт
│  └─ demo/                         # демо-данные профиля demo
└─ config/                          # properties, Clock, RestaurantCalendar, scheduling
```

### Соответствие требований, кода, тестов и UI

| Паттерн / требование | Код | Автоматизированная проверка | Действие в UI |
|---|---|---|---|
| Layered Architecture: направление зависимостей слоёв | `layered/web`, `layered/application`, `layered/infrastructure`, `layered/domain` | `ArchitectureRulesTest` (web не ходит в infrastructure, domain без Spring, application не зависит от web, infrastructure не зависит от web/application, нет связей с `hexagonal`) | Раздел `/layered/...` |
| Hexagonal Architecture: чистый домен и порты | `hexagonal/*/domain`, `hexagonal/*/application`, `hexagonal/*/adapter` | `ArchitectureRulesTest` + unit-тесты домена `hexagonal/**/domain/*Test`, контрактные IT через `/hexagonal` | Раздел `/hexagonal/...` |
| Изоляция срезов и общей инфраструктуры | `layered`, `hexagonal`, `shared` | `ArchitectureRulesTest` (срезы не зависят друг от друга, `shared` не зависит от срезов) | Переключатель «Слоистая / Гексагональная» |
| Одна БД и сквозное переключение | общая схема Flyway, независимые JPA-сущности с разными именами | `PurchasingIT.purchaseOrderCanBeContinuedInTheOtherArchitecture`, `AnalyticsFailureIT` (заказы из обоих срезов в одном отчёте) | Создать в одном режиме → переключить в шапке → продолжить |
| Transactional Outbox и атомарность выдачи | `shared/analytics/AnalyticsOutboxWriter`, вызов из `layered/application/orders/OrderService` и `hexagonal/orders/application/service/OrderService` (через `CompletedOrdersOutboxAdapter`) | `OrdersIT.fullOrderLifecycleKitchenBoardCancellationAndAnalytics` (одно событие, повторная выдача идемпотентна) | `Заказы → Выдать заказ`, затем `/report/completed-orders` |
| Relay, backoff, повтор и восстановление ClickHouse | `shared/analytics/OutboxRelay`, `ClickHouseGateway` | `AnalyticsFailureIT.failedDeliveryStaysPendingThenRecoversAndReplayDoesNotDoubleReport`, `missingClickHouseSchemaIsRecreatedOnDeliveryWithoutRestart`, `retryButtonEndpointAttemptsDeliveryAndReportsResult` | `/report/completed-orders → Повторить сейчас` |
| FEFO, просрочка, идемпотентность списания | `layered/domain/inventory/FefoConsumption`, `hexagonal/inventory/domain/FefoAllocator`, сервисы Inventory | `FefoConsumptionTest`, `FefoAllocatorTest`, `InventoryIT.fefoConsumption...`, `expiredBatchIsExcluded...` | `Склад → Расход по FEFO`, «Списать просроченные партии» |
| Инвентаризация и устаревший снимок | `InventoryCount`/`InventoryCountLine` в обоих срезах, `InventoryService` / `InventoryCountService` | `InventoryCountTest` (оба среза), `InventoryIT.inventoryCountAppliesAdjustmentAndRejectsStaleCount` | `Склад → Начать инвентаризацию → Провести инвентаризацию` |
| Критический запас и решение менеджера | `StockAlertPolicy` / `LowStockMonitor`, `StockAlert`, порт/адаптер создания черновика закупки | `StockAlertPolicyTest`, `LowStockMonitorTest`, `InventoryIT.lowStockAlert...`, `PurchasingIT.managerPurchaseDecisionCreatesPrefilledDraftAndDeferDoesNot` | `Склад → Уведомление → Создать черновик закупки / Отложить` |
| Жизненный цикл закупки и приёмки | `PurchaseOrder`/`PurchaseOrderLine` в обоих срезах, `PurchaseReceptionService`, `InventoryReceivingPort`/адаптер | `PurchaseOrderTest` (оба среза), `PurchasingIT.fullSupplyCycle...`, `allRejectedOrderReturns...`, `purchaseOrderCanBeContinued...` | `Закупки → Отправить → Подтвердить → Отгрузить → Прибытие → Приёмка` |
| Жизненный цикл заказа, снимки цен, готовность позиций | `CustomerOrder`/`CustomerOrderLine` в обоих срезах, `OrderService` | `CustomerOrderTest` (оба среза), `OrdersIT.fullOrderLifecycle...`, `ordersAndKitchenPagesExposeSharedViewModel` | `Заказы` и `Кухня` |
| Отчёт только из ClickHouse, границы периода ресторана | `shared/analytics/CompletedOrdersReportService`, `ClickHouseGateway`, `db/clickhouse/V1__completed_order_facts.sql` | `ApplicationIT`, `OrdersIT` (граница следующего дня, повторный relay), `AnalyticsFailureIT` | `/report/completed-orders` |
| Справочные данные и demo-профиль | `db/migration/V2__reference_data.sql`, `shared/demo/DemoDataInitializer` | `ApplicationIT.flywayMigrationsCreateSchemaAndReferenceData`, `DemoProfileIT` | Запуск с `SPRING_PROFILES_ACTIVE=demo` |

## Данные

- **PostgreSQL.** Flyway-миграции: `src/main/resources/db/migration/V1__schema.sql` (схема), `V2__reference_data.sql` (поставщики, продукты, меню). Hibernate работает с режимом `validate`.
- **ClickHouse.** DDL: `src/main/resources/db/clickhouse/V1__completed_order_facts.sql`. Выполняется идемпотентно при старте приложения и повторно перед доставкой, если таблица ещё не создана (например, ClickHouse был недоступен при запуске). Если ClickHouse недоступен, приложение продолжает работать, а ошибка фиксируется в состоянии outbox и отчёте.
- **Деньги.** Суммы хранятся как `numeric(12,2)` в PostgreSQL, `Decimal(12,2)` в ClickHouse и `BigDecimal` в Java. В отчёте показывается «сумма выданных заказов», а не выручка.
- **Часовой пояс.** Сроки годности и границы отчётного периода считаются по времени ресторана (`Europe/Moscow` по умолчанию). Факты в ClickHouse хранятся в UTC, дубли схлопываются через `FINAL`.

## Тестирование

```bash
# Быстрые unit- и ArchUnit-тесты без Docker
./mvnw test

# Полный набор, включая интеграционные тесты с Testcontainers (нужен Docker)
./mvnw verify
```

Интеграционные тесты (`*IT`) поднимают `postgres:17-alpine` и `clickhouse/clickhouse-server:25.8.33-alpine`, применяют Flyway и проверяют оба префикса `/layered` и `/hexagonal`:

- `InventoryIT` — поступление, FEFO, просрочка, инвентаризация, дефицит и уведомления;
- `PurchasingIT` — полный цикл поставки, возврат, решения менеджера, сквозное переключение архитектур;
- `OrdersIT` — жизненный цикл заказа, кухонная доска, отмена, outbox, relay и отчёт ClickHouse;
- `AnalyticsFailureIT` — недоступность ClickHouse, backoff, ручной повтор и дедупликация повторной вставки;
- `ApplicationIT` — миграции, стартовая страница, переключатель архитектур, отчёт и валидация периода;
- `DemoProfileIT` — демонстрационные данные профиля `demo`.

Планировщик relay в интеграционных тестах отключён (`app.analytics.relay-enabled=false`), доставка запускается явно.
