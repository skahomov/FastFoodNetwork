# План реализации FastFood Network

Статус: план реализован полностью — этапы M0–M4 выполнены, MVP готов к демонстрации.

## 1. Границы MVP и допущения

Обязательный объём:

| Область | Что реализуется |
|---|---|
| Purchasing | Черновик заказа поставщику, отправка, ответ поставщика, отгрузка, прибытие, проверка, приёмка с оприходованием или возврат |
| Inventory | Партии и сроки годности, оприходование, расход по FEFO, списание просрочки, инвентаризация и корректировка, критический запас и решение менеджера |
| Orders | Черновик, изменение состава, передача на кухню, приготовление, готовность позиций, выдача, допустимая отмена |
| Аналитика | Отчёт по выданным заказам из ClickHouse, синхронизация PostgreSQL → ClickHouse, повторная обработка и восстановление |

Вне MVP: Forecasting, Distribution, Menu, Quality, оплата, доставка, рецептурное списание, резервирование, аутентификация и роли, несколько ресторанов. Меню, поставщики и продукты — справочные данные; ответ поставщика и регистрация отгрузки/прибытия имитируются действиями в UI.

Допущения:

- один ресторан с локальным складом и прямыми поставками;
- валюта — RUB, часовой пояс ресторана по умолчанию `Europe/Moscow`;
- доступ в демо-приложении без аутентификации: разделы соответствуют ролям, но права не ограничиваются;
- срок годности вводится при приёмке принятой строки поставки;
- критический запас достигается при `доступный остаток <= критический уровень`;
- CQRS не реализуется и не заявляется.

Целевой набор архитектурных паттернов — три: **слоистая архитектура**, **гексагональная архитектура (Ports & Adapters)** и **Transactional Outbox**. Репозитории, MVC и внедрение зависимостей отдельно как архитектурные паттерны не заявляются.

## 2. Две архитектуры в одном приложении

### 2.1. Главное решение

Одно Spring Boot приложение содержит два независимых вертикальных среза:

```text
edu.ddd.cp
├─ CpApplication
├─ layered/                         # реализация №1
│  ├─ web/{purchasing,inventory,orders}
│  ├─ application/{purchasing,inventory,orders}
│  ├─ domain/{purchasing,inventory,orders}
│  └─ infrastructure/{purchasing,inventory,orders}
├─ hexagonal/                       # реализация №2
│  ├─ purchasing/{domain,application,adapter/in/web,adapter/out/...}
│  ├─ inventory/{domain,application,adapter/in/web,adapter/out/...}
│  └─ orders/{domain,application,adapter/in/web,adapter/out/...}
├─ shared/
│  ├─ kernel/                       # Money, Quantity, Unit, RestaurantCalendar, BusinessRuleException
│  ├─ ui/                           # общие шаблоны, view-модели, CSS
│  ├─ web/                          # переключатель архитектур, общие страницы
│  └─ analytics/                    # outbox, relay, ClickHouse, отчёт
└─ config/
```

Правила:

- переключение — выбор другого набора контроллеров, а не выбор реализации одного общего сервиса; общих `OrderService` с двумя реализациями нет;
- оба среза независимы: свои контроллеры, сервисы/use cases, доменные модели, репозитории, JPA-сущности и маппинг; `layered` не импортирует `hexagonal` и наоборот;
- общая только инфраструктура: схема PostgreSQL, типы ядра, HTML-шаблоны, конвейер аналитики и конфигурация;
- оба среза загружаются в один JVM одновременно; конфликты решаются разными префиксами маршрутов и уникальными именами bean-компонентов и JPA-сущностей.

### 2.2. Общая база данных

Обе архитектуры работают с одной схемой PostgreSQL. Заказ, созданный в слоистом режиме, виден и обрабатывается в гексагональном. Переключение не копирует данные и не сбрасывает состояние.

Причины: сравнение архитектур на одних данных, один набор демо-данных, одна синхронизация, контрактные тесты через оба префикса, естественный общий отчёт по всем выданным заказам.

Плата: схема БД — общий контракт. Миграции Flyway меняются вместе с обеими реализациями, `spring.jpa.hibernate.ddl-auto=validate` и сквозные тесты ловят расхождения. Альтернатива с отдельными схемами `layered` и `hexagonal` отклонена.

### 2.3. Переключение через UI

- `/` — общая стартовая страница с выбором архитектуры.
- `/layered/...` — страницы слоистой реализации.
- `/hexagonal/...` — страницы гексагональной реализации.
- В шапке — переключатель «Слоистая | Гексагональная»: заменяет первый сегмент URL, сохраняет путь и query-параметры. На общих страницах ведёт в соответствующий раздел выбранной архитектуры.
- URL — единственный источник истины; cookie можно использовать только для запоминания последнего выбора на `/`.
- Общие Thymeleaf-шаблоны получают `arch` и `basePath`; контроллеры срезов сами собирают view-модели. Шаблоны не содержат бизнес-логики.

## 3. Устройство двух архитектур

### 3.1. Слоистая реализация

```text
web → application → infrastructure → domain
          └────────→ domain
```

- `web` — Spring MVC контроллеры, формы, маппинг в общие view-модели.
- `application` — сервисы сценариев с `@Transactional`, оркестрация репозиториев и вызовов соседнего контекста.
- `infrastructure` — Spring Data JPA репозитории.
- `domain` — JPA-сущности с бизнес-методами и инвариантами. Модель не анемичная: правила переходов, FEFO и запрет отмены живут в сущностях.

Purchasing → Inventory: сервис приёмки вызывает публичный сервис Inventory в той же транзакции. Прямой доступ к репозиториям чужого контекста запрещён ArchUnit.

### 3.2. Гексагональная реализация

```text
adapter.in.web → application (входные порты + use cases) → domain
                         ↓
                  выходные порты
                         ↑
           adapter.out.persistence / analytics / inventory
```

- `domain` — чистый Java-код: агрегаты, value objects, бизнес-правила; без Spring, JPA и Jakarta Validation.
- `application` — use cases, реализующие входные порты, и выходные порты. Здесь допустимы `@Transactional` и Spring-аннотации компонентов; JPA и web-классов здесь нет.
- `adapter.in.web` — контроллеры, вызывающие входные порты.
- `adapter.out.persistence` — JPA-сущности и репозитории, маппинг «домен ↔ таблица».
- `adapter.out.analytics` — реализация порта публикации `CustomerOrderCompleted` через общий outbox.
- `adapter.out.inventory` в Purchasing — реализация порта `InventoryReceivingPort`, вызывающая входной порт Inventory.

Примеры портов: `PurchaseOrderRepository`, `StockBatchRepository`, `CustomerOrderRepository`, `InventoryReceivingPort`, `CompletedOrdersPort`, `RestaurantCalendar`. В unit-тестах они заменяются fakes/in-memory реализациями.

### 3.3. Паттерны и доказательства

| Паттерн | Требование | Где в коде | Как проверяется |
|---|---|---|---|
| Layered Architecture | Управляемая зависимость слоёв, отдельная реализация | `layered/**` | ArchUnit: web не ходит в репозитории, domain не зависит от Spring, нет связей с `hexagonal`; контрактные тесты `/layered/**` |
| Hexagonal Architecture | Изоляция домена и заменяемость интеграций | `hexagonal/**` | ArchUnit: domain чистый, application не зависит от адаптеров; тесты use cases с fake-портами; контрактные тесты `/hexagonal/**` |
| Transactional Outbox | Надёжная доставка в ClickHouse без потери операций | `shared/analytics/**` + `analytics_outbox` | Тесты атомарности, повторной доставки, недоступности ClickHouse и восстановления; отчёт в UI |

Outbox — общий инфраструктурный паттерн, считается один раз.

## 4. Функциональная модель MVP

### 4.1. Purchasing

```text
DRAFT → SENT → CONFIRMED → SHIPPED → ARRIVED → ACCEPTED
              ↘ REJECTED                 ↘ ACCEPTED_WITH_RETURN / RETURNED
```

- отправка только из непустого `DRAFT`, после отправки состав не меняется;
- отказ поставщика возможен только до отгрузки и переводит заказ в `REJECTED`;
- отгрузка и прибытие регистрируются отдельными действиями;
- приёмка только для `ARRIVED`, требует решения по каждой строке;
- принятая строка требует срока годности и создаёт поступление в Inventory в той же транзакции;
- отклонённая строка помечается возвратом и не увеличивает запас;
- повторная обработка принятой строки идемпотентна; попытка изменить решение по строке отклоняется.

### 4.2. Inventory

- Остаток хранится партиями: количество, срок годности, дата поступления.
- Пригодный остаток: `remaining > 0` и `expiryDate >= сегодня(Europe/Moscow)`. Срок годности включительный.
- Расход по FEFO: сортировка по сроку годности, затем по дате поступления и идентификатору. Расход положителен и не превышает пригодный остаток. При нехватке — ошибка без частичного изменения.
- Просрочка списывается отдельным действием; повторный запуск не создаёт новых движений.
- Инвентаризация фиксирует снимок остатка партии и версию запаса продукта. При проведении версия сверяется: если запас изменился после подсчёта, корректировка отклоняется и требуется пересчёт.
- Конкурентные складские операции блокируют строку продукта, затем изменяемые партии.
- Каждое изменение остатка отражается в журнале движений; поступление из приёмки уникально по идентификатору строки поставки.
- После изменения остатка пересчитывается доступное количество. Если оно `<= критического` и открытого уведомления нет, создаётся уведомление о дефиците. Когда запас снова выше уровня, уведомление закрывается.
- Менеджер по уведомлению выбирает «Создать черновик закупки» с предзаполненной позицией или «Отложить» с комментарием. Решение сохраняется; закупка не создаётся автоматически.

### 4.3. Orders

```text
DRAFT → PLACED → IN_PREPARATION → READY → COMPLETED
   ↘        ↘
        CANCELLED
```

- `DRAFT`: добавление, изменение и удаление позиций; отмена разрешена.
- `PLACED`: заказ передан на кухню, состав заморожен; название, цена и сумма зафиксированы; отмена ещё разрешена.
- `IN_PREPARATION`: кухня начала приготовление; отмена запрещена; готовность отмечается по каждой позиции отдельно.
- `READY`: все позиции готовы; заказ становится готовым автоматически; можно выдать.
- `COMPLETED`: выдан; переход записывает `completed_at` и в той же транзакции создаёт `CustomerOrderCompleted` в outbox. Повторная выдача не создаёт второе событие.
- `CANCELLED`: терминальное состояние; в аналитику не попадает.

Передача на кухню запрещена для пустого черновика. В черновике строки содержат текущие название/цену из меню; в момент передачи на кухню они повторно фиксируются и дальше не меняются.

## 5. Хранение данных

### 5.1. Имена таблиц

Имена в БД — английские, `snake_case`, во множественном числе. Русские названия — только для понимания, в SQL/JPA/схемах не используются.

| Имя в БД | Русское название (для понимания) | Контекст |
|---|---|---|
| `products` | Продукты | справочник |
| `suppliers` | Поставщики | справочник |
| `menu_items` | Позиции меню | справочник |
| `purchase_orders` | Заказы поставщикам | Purchasing |
| `purchase_order_lines` | Строки заказа поставщику | Purchasing |
| `stock_batches` | Партии запаса | Inventory |
| `stock_movements` | Движения запаса | Inventory |
| `inventory_counts` | Инвентаризации | Inventory |
| `inventory_count_lines` | Строки инвентаризации | Inventory |
| `stock_alerts` | Уведомления о критическом запасе | Inventory |
| `customer_orders` | Заказы посетителей | Orders |
| `customer_order_lines` | Позиции заказа посетителя | Orders |
| `analytics_outbox` | Исходящие события для аналитики | аналитика |
| `completed_order_facts` | Факты выданных заказов | ClickHouse |

### 5.2. Почему такие группы

- Справочники: `products` — складская номенклатура, `menu_items` — блюдо и его цена, `suppliers` — поставщик для закупки. Рецептура не нужна: рецептурное списание вне MVP.
- Purchasing: заказ — агрегат, строки — дочерняя сущность, потому что приёмка и возврат выполняются по строкам, а повторная приёмка проверяется по строке.
- Inventory: партии нужны для FEFO и сроков; журнал движений — для истории, связи с приёмкой и доказательства отсутствия повторного поступления (это не Event Sourcing: текущее состояние хранится в партии); инвентаризация и строки — отдельный процесс со снимком; уведомление о дефиците — отдельная запись со статусом и решением менеджера.
- Orders: заказ — агрегат, строки — потому что готовность отмечается по каждой позиции, а название/цена фиксируются в строке.
- Аналитика: outbox в PostgreSQL — надёжная передача в той же транзакции; `completed_order_facts` и `CompletedOrdersStats` в ClickHouse — производная витрина и запрос отчёта.
- Отдельных таблиц для ролей, истории заказа и ошибок outbox нет: аутентификация вне MVP, ошибки и повторы хранятся в колонках outbox.

### 5.3. Деньги

Деньги хранятся как `numeric(12,2)` в PostgreSQL, `Decimal(12,2)` в ClickHouse и `BigDecimal` в Java.

- `float`/`double`/`real` отклонены: двоичная дробь неточно представляет десятичные суммы, накопление ошибок и сравнение на равенство ломают отчёт.
- `numeric` — точная десятичная арифметика с двумя знаками, как копейки; сумма строки = цена × количество считается в домене через `BigDecimal`.
- `bigint` в копейках — рабочий вариант, но усложняет SQL и читаемость схемы; `numeric(12,2)` даёт ту же точность.
- `money` — специфичный для PostgreSQL тип, не переносится в ClickHouse.
- `numeric(12,2)` допускает до 9 999 999 999,99; мультивалютность вне MVP.

### 5.4. Схема PostgreSQL (V1)

```sql
CREATE TABLE products (
    id             uuid PRIMARY KEY,
    name           varchar(200) NOT NULL,
    unit           varchar(20)  NOT NULL,
    critical_level numeric(12,3) NOT NULL CHECK (critical_level >= 0),
    stock_version  integer NOT NULL DEFAULT 0,
    created_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_products_name UNIQUE (name),
    CONSTRAINT chk_products_unit CHECK (unit IN ('kg', 'l', 'pcs'))
);

CREATE TABLE suppliers (
    id         uuid PRIMARY KEY,
    name       varchar(200) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_suppliers_name UNIQUE (name)
);

CREATE TABLE menu_items (
    id         uuid PRIMARY KEY,
    name       varchar(200) NOT NULL,
    price      numeric(12,2) NOT NULL CHECK (price >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_menu_items_name UNIQUE (name)
);

CREATE TABLE purchase_orders (
    id          uuid PRIMARY KEY,
    supplier_id uuid NOT NULL REFERENCES suppliers(id),
    status      varchar(20) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_purchase_orders_status
        CHECK (status IN ('DRAFT', 'SENT', 'CONFIRMED', 'REJECTED', 'SHIPPED', 'ARRIVED',
                          'ACCEPTED', 'ACCEPTED_WITH_RETURN', 'RETURNED'))
);

CREATE TABLE purchase_order_lines (
    id                uuid PRIMARY KEY,
    purchase_order_id uuid NOT NULL REFERENCES purchase_orders(id),
    product_id        uuid NOT NULL REFERENCES products(id),
    quantity          numeric(12,3) NOT NULL CHECK (quantity > 0),
    status            varchar(20) NOT NULL DEFAULT 'NEW',
    rejection_reason  varchar(500),
    inspected_at      timestamptz,
    CONSTRAINT uq_purchase_order_lines_order_product UNIQUE (purchase_order_id, product_id),
    CONSTRAINT chk_purchase_order_lines_status CHECK (status IN ('NEW', 'ACCEPTED', 'REJECTED'))
);

CREATE TABLE stock_batches (
    id                     uuid PRIMARY KEY,
    product_id             uuid NOT NULL REFERENCES products(id),
    purchase_order_line_id uuid UNIQUE REFERENCES purchase_order_lines(id),
    quantity_received      numeric(12,3) NOT NULL CHECK (quantity_received > 0),
    quantity_remaining     numeric(12,3) NOT NULL,
    expiry_date            date NOT NULL,
    received_at            timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_stock_batches_remaining
        CHECK (quantity_remaining >= 0 AND quantity_remaining <= quantity_received)
);

CREATE TABLE stock_movements (
    id             uuid PRIMARY KEY,
    batch_id       uuid NOT NULL REFERENCES stock_batches(id),
    product_id     uuid NOT NULL REFERENCES products(id),
    kind           varchar(20) NOT NULL,
    quantity_delta numeric(12,3) NOT NULL CHECK (quantity_delta <> 0),
    occurred_at    timestamptz NOT NULL DEFAULT now(),
    cause_id       uuid,
    CONSTRAINT chk_stock_movements_kind
        CHECK (kind IN ('RECEIPT', 'CONSUMPTION', 'EXPIRY_WRITEOFF', 'INVENTORY_ADJUSTMENT')),
    CONSTRAINT chk_stock_movements_sign CHECK (
        (kind = 'RECEIPT' AND quantity_delta > 0)
        OR (kind IN ('CONSUMPTION', 'EXPIRY_WRITEOFF') AND quantity_delta < 0)
        OR kind = 'INVENTORY_ADJUSTMENT'
    )
);
CREATE INDEX ix_stock_movements_batch ON stock_movements(batch_id, occurred_at);

CREATE TABLE inventory_counts (
    id           uuid PRIMARY KEY,
    status       varchar(20) NOT NULL DEFAULT 'IN_PROGRESS',
    created_at   timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    CONSTRAINT chk_inventory_counts_status CHECK (status IN ('IN_PROGRESS', 'APPLIED', 'STALE'))
);

CREATE TABLE inventory_count_lines (
    id            uuid PRIMARY KEY,
    count_id      uuid NOT NULL REFERENCES inventory_counts(id),
    batch_id      uuid NOT NULL REFERENCES stock_batches(id),
    snapshot_qty  numeric(12,3) NOT NULL CHECK (snapshot_qty >= 0),
    counted_qty   numeric(12,3) NOT NULL CHECK (counted_qty >= 0),
    stock_version integer NOT NULL,
    CONSTRAINT uq_inventory_count_lines_count_batch UNIQUE (count_id, batch_id)
);

CREATE TABLE stock_alerts (
    id               uuid PRIMARY KEY,
    product_id       uuid NOT NULL REFERENCES products(id),
    status           varchar(20) NOT NULL DEFAULT 'OPEN',
    opened_at        timestamptz NOT NULL DEFAULT now(),
    closed_at        timestamptz,
    decision         varchar(20),
    decision_comment varchar(500),
    CONSTRAINT chk_stock_alerts_status CHECK (status IN ('OPEN', 'DECIDED', 'CLOSED')),
    CONSTRAINT chk_stock_alerts_decision CHECK (decision IS NULL OR decision IN ('PURCHASE', 'DEFER'))
);
CREATE UNIQUE INDEX uq_stock_alerts_open_product ON stock_alerts(product_id) WHERE status = 'OPEN';

CREATE TABLE customer_orders (
    id           uuid PRIMARY KEY,
    status       varchar(20) NOT NULL,
    total_amount numeric(12,2) NOT NULL DEFAULT 0 CHECK (total_amount >= 0),
    created_at   timestamptz NOT NULL DEFAULT now(),
    placed_at    timestamptz,
    started_at   timestamptz,
    ready_at     timestamptz,
    completed_at timestamptz,
    CONSTRAINT chk_customer_orders_status
        CHECK (status IN ('DRAFT', 'PLACED', 'IN_PREPARATION', 'READY', 'COMPLETED', 'CANCELLED'))
);

CREATE TABLE customer_order_lines (
    id             uuid PRIMARY KEY,
    order_id       uuid NOT NULL REFERENCES customer_orders(id),
    menu_item_id   uuid NOT NULL REFERENCES menu_items(id),
    name_snapshot  varchar(200) NOT NULL,
    price_snapshot numeric(12,2) NOT NULL CHECK (price_snapshot >= 0),
    quantity       integer NOT NULL CHECK (quantity > 0),
    line_total     numeric(12,2) NOT NULL CHECK (line_total >= 0),
    is_ready       boolean NOT NULL DEFAULT false,
    CONSTRAINT uq_customer_order_lines_order_item UNIQUE (order_id, menu_item_id)
);

CREATE TABLE analytics_outbox (
    id              uuid PRIMARY KEY,
    event_type      varchar(50) NOT NULL,
    aggregate_id    uuid NOT NULL,
    payload_json    jsonb NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now(),
    processed_at    timestamptz,
    attempts        integer NOT NULL DEFAULT 0,
    last_error      varchar(1000),
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_analytics_outbox_event_aggregate UNIQUE (event_type, aggregate_id),
    CONSTRAINT chk_analytics_outbox_event_type CHECK (event_type IN ('CustomerOrderCompleted'))
);
CREATE INDEX ix_analytics_outbox_pending ON analytics_outbox(next_attempt_at) WHERE processed_at IS NULL;
```

Пояснения:

- `stock_batches.purchase_order_line_id` уникален — защита от повторного поступления по одной строке поставки на уровне БД.
- Частичный уникальный индекс `uq_stock_alerts_open_product` не даёт открыть два уведомления по одному продукту.
- Строка инвентаризации привязана к партии; версия запаса продукта сверяется при проведении. Несовпадение версии — корректировка отклоняется.
- FEFO: `ORDER BY expiry_date, received_at, id` по партиям с `quantity_remaining > 0 AND expiry_date >= today(restaurant tz)` и блокировкой строк.
- Снимки названия/цены в строке заказа заполняются из меню в черновике, повторно фиксируются при передаче на кухню и далее не меняются.
- `analytics_outbox` уникален по `(event_type, aggregate_id)`; выдача заказа и вставка события выполняются одной транзакцией.

### 5.5. ClickHouse и синхронизация

```sql
CREATE TABLE IF NOT EXISTS completed_order_facts
(
    order_id UUID,
    completed_at DateTime64(3, 'UTC'),
    amount Decimal(12, 2),
    currency LowCardinality(String),
    source_architecture LowCardinality(String),
    event_id UUID,
    ingested_at DateTime64(3, 'UTC') DEFAULT now64(3)
)
ENGINE = ReplacingMergeTree(ingested_at)
ORDER BY order_id;
```

Отчёт `CompletedOrdersStats` читает только ClickHouse:

```sql
SELECT count() AS orders_count,
       coalesce(sum(amount), toDecimal64(0, 2)) AS total_amount
FROM completed_order_facts FINAL
WHERE completed_at >= fromUnixTimestamp64Milli(:fromMs)
  AND completed_at <  fromUnixTimestamp64Milli(:toMs);
```

- `FINAL` схлопывает дубликаты по `order_id`; таблица не партиционируется, чтобы ключ не оказался в разных партициях.
- Пользователь выбирает локальные даты включительно; приложение переводит их в UTC-интервал `[начало первого дня, начало дня после последнего)` в зоне ресторана.
- В интерфейсе это «сумма выданных заказов», не «выручка».
- При недоступном ClickHouse отчёт показывает ошибку, а не подменяется запросом в PostgreSQL.
- На странице отчёта показывается состояние очереди outbox из PostgreSQL: сколько событий ожидает отправки, последняя ошибка.
- Целевая задержка — не более 5 секунд при штатной работе; после восстановления ClickHouse — не более 10 секунд или немедленно по кнопке «Повторить сейчас».
- Доставка at-least-once: relay раз в секунду забирает pending-события через `FOR UPDATE SKIP LOCKED`, отправляет факт в ClickHouse и помечает обработанным; при ошибке сохраняет `attempts`, `last_error`, `next_attempt_at` (1 → 2 → 4 → … до 10 с). Сбой между вставкой в ClickHouse и подтверждением в PostgreSQL приводит к повторной вставке, которую устраняет `FINAL`.
- Приложение запускается при недоступном ClickHouse. DDL ClickHouse выполняется идемпотентным инициализатором приложения и повторно перед доставкой, если таблица отсутствует: Flyway Community не поддерживает ClickHouse.

Это не CQRS: отдельной модели записи и чтения для команд и операционных запросов нет; ClickHouse используется только для обязательной аналитической витрины.

## 6. Зависимости и конфигурация

### 6.1. `pom.xml`

Оставить: parent Boot 4.1.0, Java 21, `spring-boot-starter-webmvc`, `spring-boot-starter-thymeleaf`, `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `postgresql` runtime, `spring-boot-starter-webmvc-test`, `spring-boot-testcontainers`, `testcontainers-junit-jupiter`, `testcontainers-postgresql`.

Добавить:

| Зависимость | Область | Зачем |
|---|---|---|
| `org.springframework.boot:spring-boot-starter-jdbc` | compile | Явно объявить JDBC/Hikari/JdbcClient для outbox и ClickHouse |
| `org.springframework.boot:spring-boot-starter-validation` | compile | Bean Validation для форм; бизнес-правила остаются в домене |
| `com.clickhouse:clickhouse-jdbc:0.9.0`, classifier `all` | runtime | JDBC-драйвер ClickHouse; Boot BOM не управляет версией, shaded `all` снижает риск конфликтов |
| `org.springframework.boot:spring-boot-starter-test` | test | Явная база JUnit/AssertJ для unit- и ArchUnit-тестов |
| `com.tngtech.archunit:archunit-junit5:1.5.1` | test | Проверки зависимостей слоёв и портов |
| `org.testcontainers:testcontainers-clickhouse` | test | Интеграционные тесты с реальным ClickHouse; версия из Boot BOM |

Удалить: `spring-boot-starter-data-jpa-test`, `spring-boot-starter-flyway-test`, `spring-boot-starter-thymeleaf-test` — не нужны при тестах через `@SpringBootTest` + Testcontainers и обычные unit-тесты.

Добавить `maven-failsafe-plugin` для `*IT`: `./mvnw test` — быстрые unit/ArchUnit-тесты без Docker, `./mvnw verify` — полный набор с Testcontainers.

Не добавлять: H2, Kafka/RabbitMQ, Debezium, Spring Batch, Quartz, Spring Security, MapStruct, Lombok, ShedLock, Flyway-плагин для ClickHouse, `spring-boot-docker-compose`.

### 6.2. Конфигурация и инфраструктура

- `application.yml` с переменными окружения: PostgreSQL, ClickHouse, часовой пояс, интервал relay, retry.
- `spring.jpa.hibernate.ddl-auto=validate`, `open-in-view=false`, время UTC.
- ClickHouse — отдельный Hikari-пул, создаваемый вручную; не регистрируется как Spring `DataSource` bean. Ленивое подключение, короткий timeout, отсутствие ClickHouse не валит запуск приложения.
- `compose.yaml`: PostgreSQL `postgres:17-alpine`, ClickHouse `clickhouse/clickhouse-server:25.8.33-alpine`, приложение, healthchecks, volumes, зафиксированные теги. Multi-stage `Dockerfile`, запуск `docker compose up --build`.
- Разработка: `docker compose up -d postgres clickhouse`, затем `./mvnw spring-boot:run`. Тесты: `./mvnw test` и `./mvnw verify`.
- `TestcontainersConfiguration`: PostgreSQL + ClickHouse; PostgreSQL через `@ServiceConnection`, ClickHouse — через `@DynamicPropertySource`. В IT планировщик отключён, relay вызывается явно.
- Демо-данные — отдельный профиль `demo`, после Flyway; тесты используют только справочные данные из миграций.
- Flyway: `V1__schema.sql`, `V2__reference_data.sql`. ClickHouse DDL — `db/clickhouse/V1__completed_order_facts.sql`, идемпотентный инициализатор.

## 7. Тестирование

### 7.1. Unit-тесты домена (M1–M3)

Для каждой архитектуры отдельно:

- FEFO: партии 3 кг и 4 кг, расход 5 кг оставляет 2 кг во второй партии;
- расход сверх остатка не изменяет ни одну партию;
- просроченная партия исключена из расхода; срок годности включительный на границе дня ресторана;
- повторное списание просрочки идемпотентно;
- устаревшая корректировка инвентаризации отклоняется;
- непустой черновик заказа поставщику, отказ только до отгрузки;
- приёмка требует проверки, повторная приёмка не удваивает запас;
- заказ: изменение состава только в `DRAFT`, снимок цены при передаче на кухню, готовность заказа только после всех позиций, отмена до начала приготовления и запрет после;
- критический запас: уведомление создаётся один раз, решение менеджера сохраняется, уведомление закрывается после пополнения.

### 7.2. Интеграционные тесты с Testcontainers (M1–M3)

Один набор сценариев, параметризованный по префиксу `/layered` и `/hexagonal`, через MockMvc:

- полный цикл поставки: создание → отправка → подтверждение → отгрузка → прибытие → приёмка/возврат → остаток появился только по принятым строкам;
- повторная приёмка и повторная выдача не создают повторных фактов;
- полный цикл заказа, кухонная доска, отмена и запреты;
- управление дефицитом: расход → уведомление → решение менеджера → черновик закупки;
- сквозное переключение: заказ создан в одном режиме, продолжен и завершён в другом;
- отчёт: завершённый заказ появляется в ClickHouse, повторная обработка не меняет count/sum, отменённый заказ не учитывается, границы периода считаются по часовому поясу ресторана;
- сбой: ClickHouse недоступен → заказ завершён, событие в очереди; ClickHouse восстановлен → relay досылает, отчёт обновляется; сбой после вставки в ClickHouse до отметки в PostgreSQL → повтор не удваивает показатели.

### 7.3. ArchUnit

- `layered` и `hexagonal` не зависят друг от друга;
- `shared` не зависит от срезов;
- в `layered`: web не обращается к репозиториям, domain не использует Spring, инфраструктура не зависит от web/application;
- в `hexagonal`: domain не использует Spring/JPA, application не зависит от адаптеров и web, адаптеры не зависят от других адаптеров напрямую;
- нарушение любого правила валит сборку.

### 7.4. Соответствие демонстрации на защите

Каждый пункт демонстрации из PDF имеет UI-маршрут и автоматизированный тест: приёмка и оприходование, возврат, нарушение складского ограничения, выдача заказа, допустимая и запрещённая отмена, обновление отчёта, повторная обработка, восстановление после сбоя. Для каждого паттерна в README фиксируется связка «требование → код → тест → действие в UI».

## 8. Порядок реализации

1. **M0. Каркас (выполнен).** POM, `application.yml`, `compose.yaml`, `Dockerfile`, Flyway-схема и справочные данные, ClickHouse-инициализатор и базовый отчёт, demo-профиль, общие шаблоны, переключатель архитектур, каркас обоих срезов, ArchUnit, Testcontainers, README.
2. **M1. Inventory в обеих архитектурах (выполнен).** Партии, оприходование, FEFO, списание, инвентаризация, критический запас. Unit-тесты и сквозные тесты для обоих префиксов.
3. **M2. Purchasing в обеих архитектурах (выполнен).** Жизненный цикл заказа поставщику и приёмка; взаимодействие с Inventory; уведомления о дефиците и решение менеджера.
4. **M3. Orders и аналитика (выполнен).** Жизненный цикл заказа, кухонная доска, outbox, relay, ClickHouse, отчёт, обработка сбоев.
5. **M4. Стабилизация (выполнен).** Полные ArchUnit-правила, контрактные тесты обоих режимов, сценарий демонстрации сбоя и восстановления, README с запуском и таблицей соответствия требованиям, проверка `./mvnw verify`.

Критерий готовности этапа: сценарий работает в обоих режимах через UI, бизнес-правила покрыты тестами, архитектурные правила проходят, переключение архитектуры не меняет данные и итоговый отчёт.
