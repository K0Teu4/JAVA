# ДЗ2. Варианты задачи 5

Номер варианта — id в списке группы. Часть А — обёртка, часть Б — поведение. Условие задачи — в [README.md](README.md).

| id | Часть А                       | Часть Б                     |
|----|-------------------------------|-----------------------------|
| 1  | А1 `CachingOrderHistory`      | Б1 цепочка проверок заказа  |
| 2  | А2 `AuditingOrderRepository`  | Б1 цепочка проверок заказа  |
| 3  | А3 `BroadcastNotifier`        | Б1 цепочка проверок заказа  |
| 4  | А4 `FallbackNotifier`         | Б1 цепочка проверок заказа  |
| 5  | А5 `QuietHoursNotifier`       | Б1 цепочка проверок заказа  |
| 6  | А6 `ThrottlingNotifier`       | Б1 цепочка проверок заказа  |
| 7  | А1 `CachingOrderHistory`      | Б2 событие `OrderShipped`   |
| 8  | А2 `AuditingOrderRepository`  | Б2 событие `OrderShipped`   |
| 9  | А3 `BroadcastNotifier`        | Б2 событие `OrderShipped`   |
| 10 | А4 `FallbackNotifier`         | Б2 событие `OrderShipped`   |
| 11 | А5 `QuietHoursNotifier`       | Б2 событие `OrderShipped`   |
| 12 | А6 `ThrottlingNotifier`       | Б2 событие `OrderShipped`   |
| 13 | А1 `CachingOrderHistory`      | Б3 событие `OrderCancelled` |
| 14 | А2 `AuditingOrderRepository`  | Б3 событие `OrderCancelled` |
| 15 | А3 `BroadcastNotifier`        | Б3 событие `OrderCancelled` |
| 16 | А4 `FallbackNotifier`         | Б3 событие `OrderCancelled` |
| 17 | А5 `QuietHoursNotifier`       | Б3 событие `OrderCancelled` |
| 18 | А6 `ThrottlingNotifier`       | Б3 событие `OrderCancelled` |
| 19 | А1 `CachingOrderHistory`      | Б4 цепочка выбора канала    |
| 20 | А2 `AuditingOrderRepository`  | Б4 цепочка выбора канала    |
| 21 | А3 `BroadcastNotifier`        | Б4 цепочка выбора канала    |
| 22 | А4 `FallbackNotifier`         | Б4 цепочка выбора канала    |
| 23 | А5 `QuietHoursNotifier`       | Б4 цепочка выбора канала    |
| 24 | А6 `ThrottlingNotifier`       | Б4 цепочка выбора канала    |
| 25 | А7 `MessageTemplates`         | Б1 цепочка проверок заказа  |
| 26 | А7 `MessageTemplates`         | Б2 событие `OrderShipped`   |

Время во всех примерах — по Челябинску: часы `Clock.fixed(..., ZoneId.of("Asia/Yekaterinburg"))`, смещение `+05:00`.
«Сейчас», «сегодня», «час», «минута» — всегда по часам `Clock` из конструктора.


## Часть А. Обёртка

Все классы части А подключаются в `OrderFlowConfig` так, чтобы вывод `Main` остался прежним.

### А1. `CachingOrderHistory` — кэширующий прокси

`app.CachingOrderHistory implements OrderHistory`, конструктор `(OrderHistory inner, Clock clock, Duration ttl)`.

* Первый `findAll()` обращается к `inner` и запоминает результат и момент.
* Следующие `findAll()` раньше, чем через `ttl` от этого момента, отвечают запомненным списком без обращения
  к `inner`. Ровно через `ttl` и позже — снова обращение к `inner`, отсчёт заново.
* `invalidate()` — забыть запомненное: следующий `findAll()` идёт в `inner`.
* `ttl` нулевой или отрицательный — `IllegalArgumentException`.

Отчёты в `OrderFlowConfig` получают кэширующую историю. Пример: `ttl` 1 минута, первый `findAll()` в 10:00:00;
в 10:00:59 — из кэша, в 10:01:00 — снова `inner`.

### А2. `AuditingOrderRepository` — прокси с журналом

`app.AuditingOrderRepository implements OrderRepository`, конструктор
`(OrderRepository inner, Clock clock, AuditLog log)`; `app.AuditLog` — порт с методом `void record(String line)`.

Каждый вызов передаётся `inner`, после него в журнал пишется строка. Время — `yyyy-MM-dd HH:mm:ss`:

| Вызов | Строка журнала |
|---|---|
| `nextId()` | `2026-12-10 10:00:00 nextId ORD-1` |
| `save(order)` | `2026-12-10 10:00:00 save ORD-1 NEW` — статус заказа |
| `find(id)`, заказ есть | `2026-12-10 10:00:00 find ORD-1 found` |
| `find(id)`, заказа нет | `2026-12-10 10:00:00 find ORD-9 missing` |
| `findAll()` | `2026-12-10 10:00:00 findAll 3` — сколько заказов |

Если `inner` бросил исключение, пишется строка с `failed` вместо результата (`... save ORD-1 failed`) и исключение
пробрасывается. В `Main` журнал копится в памяти и не печатается.

### А3. `BroadcastNotifier` — рассылка всем, сбой одного не мешает остальным

У `CompositeNotifier` есть слабое место: если первый нотификатор бросил исключение, остальные уведомление
не получают. Нужен компоновщик, который доводит уведомление до всех и запоминает сбои.

`app.BroadcastNotifier implements Notifier`, конструктор `(List<Notifier> members, Clock clock)`, список не пустой,
иначе `IllegalArgumentException`.

* Каждое уведомление передаётся всем участникам по порядку. Если участник бросил `RuntimeException`, рассылка
  продолжается со следующего.
* Каждый сбой записывается в журнал: `2026-12-10 10:00:00 orderPaid ORD-1 #2: Шлюз не ответил` — время
  (`yyyy-MM-dd HH:mm:ss`), событие, заказ, номер участника с 1, сообщение исключения.
  `List<String> failures()` — журнал с момента создания.
* Если хотя бы один участник упал, после рассылки бросается `NotificationFailedException`, первое исключение — в
  `getCause()`. Если упали все — тоже.
* Участником может быть другой `BroadcastNotifier`: его сбой для внешнего — один сбой участника.

В `OrderFlowConfig` `BroadcastNotifier` заменяет `CompositeNotifier`, порядок участников прежний.

Пример: участники почта, SMS, бухгалтерия; SMS падает в 10:00:00 на `orderPaid` по `ORD-1`. Почта и бухгалтерия
уведомление получили, в журнале одна строка `... orderPaid ORD-1 #2: ...`, вызов закончился
`NotificationFailedException`.

### А4. `FallbackNotifier` — запасные каналы

`app.FallbackNotifier implements Notifier`, конструктор `(List<Notifier> channels, Clock clock)`, список не пустой.

* Каждое уведомление пробуется по каналам по порядку до первого, который не бросил `NotificationFailedException`.
  Остальные исключения пробрасываются сразу.
* Если не смог ни один канал — `NotificationFailedException`.
* У каждого канала — счётчик неудач подряд; успех его обнуляет. Третья неудача подряд выключает канал на минуту
  от момента этой неудачи: выключенный канал пропускается. Через минуту канал снова пробуется, счёт неудач
  начинается заново.

Пример: каналы SMS и почта, SMS падает. Уведомления в 10:00:00, 10:00:10, 10:00:20 — каждое пробует SMS, затем
доходит почтой. В 10:00:30 и 10:01:19 SMS пропускается. В 10:01:20 SMS пробуется снова.

### А5. `QuietHoursNotifier` — тихие часы

`app.QuietHoursNotifier implements Notifier`, конструктор `(Notifier inner, Clock clock)`.

* Тихие часы — с 22:00 включительно до 09:00 не включительно.
* В тихие часы `orderPlaced`, `orderPaid`, `orderShipped` копятся в очереди, `inner` их пока не получает.
  `orderCancelled` передаётся сразу: клиент должен узнать о деньгах.
* Первый вызов вне тихих часов сначала передаёт `inner` всё накопленное в порядке поступления, потом свой.
* `flush()` — передать накопленное сейчас, в любое время (так его вызовет планировщик в 09:00).

В `Main` тихие часы честно работают: ночью уведомления копятся и вывод короче. Проверочные тесты запускают
`Main.run` с дневными часами.

Пример: `orderPlaced` в 21:59:59 уходит сразу, в 22:00:00 — в очередь; `orderPaid` в 08:59:59 — в очередь;
`orderShipped` в 09:00:00 — сначала два накопленных, потом он.

### А6. `ThrottlingNotifier` — не больше N в час

`app.ThrottlingNotifier implements Notifier`, конструктор `(Notifier inner, Clock clock, int perHour)`.

* Одному клиенту (по `Customer.id()`) — не больше `perHour` уведомлений за последний час: учитываются отправленные
  в промежутке (сейчас − 1 ч, сейчас]. Лишние не передаются `inner` и пропадают.
* `orderCancelled` передаётся всегда и тоже учитывается.
* `dropped()` — сколько уведомлений пропало с момента создания.
* `perHour < 1` — `IllegalArgumentException`.

Пример, `perHour` = 2, один клиент: 10:00 и 10:30 — переданы, 10:45 — пропало, 11:00 — передано (уведомление
10:00 уже вне часа), 11:10 — пропало.

### А7. `MessageTemplates` — абстрактная фабрика текстов

Магазин открывается для англоязычных клиентов. Тексты и формат денег должны быть согласованы: английская фраза
с суммой `3490.00 руб.` — ошибка.

* `infra.MessageTemplates` — фабрика с двумя методами: `Phrases phrases()` и `MoneyFormat moneyFormat()`.
  `infra.Phrases` — тексты четырёх событий и приписки об экспресс-доставке; `infra.MoneyFormat` —
  `String format(Money money)`. Методы `Phrases` придумайте сами.
* `infra.RuTemplates` и `infra.EnTemplates` — два семейства.
* `ConsoleNotifier` — конструктор `(MessageTemplates templates)`; конструктор без параметров — русское семейство.
  С `RuTemplates` вывод прежний.

| | `RuTemplates` | `EnTemplates` |
|---|---|---|
| деньги | `3490.00 руб.` | `RUB 3490.00` |
| принят | `Анна, заказ ORD-1 принят. Сумма: 3490.00 руб.` | `Anna, order ORD-1 placed. Total: RUB 3490.00` |
| экспресс | ` Экспресс-доставка: привезём завтра.` | ` Express delivery: tomorrow.` |
| оплачен | `Заказ ORD-1 оплачен` | `Order ORD-1 paid` |
| отправлен | `Заказ ORD-1 передан в доставку, срок 1 дн.` | `Order ORD-1 shipped, 1 day(s)` |
| отменён | `Заказ ORD-1 отменён` | `Order ORD-1 cancelled` |

Префиксы `[EMAIL ...]`, `[SMS ...]` и правило выбора канала — прежние. Имя клиента печатается как есть.


## Часть Б. Поведение

### Б1. Цепочка проверок заказа

Сейчас `PlaceOrder` сам проверяет срок промокода. Проверок будет больше, и каждая решает: отклонить заказ,
передать дальше или пропустить остальные.

* `app.OrderCheck` — звено: `void check(Order order, OrderCheckChain chain)`. `app.OrderCheckChain` —
  `void proceed(Order order)`: передать следующему звену. Отклонить заказ — `IllegalArgumentException`.
* `PlaceOrder` — новый конструктор `(OrderRepository orders, Notifier notifier, List<OrderCheck> checks)`.
  Заказ, прошедший цепочку, сохраняется и уведомляется; отклонённый — нет. Прежний конструктор
  `(orders, notifier, clock)` остаётся и равен цепочке из одной проверки промокода.
* Звенья в `app`:
  * `PromoValidCheck(Clock clock)` — промокод истёк: `Промокод NEWYEAR15 истёк`. Проверка переезжает из `PlaceOrder`.
  * `MaxTotalCheck(Money max)` — сумма заказа больше `max`: `Сумма 65490.00 руб. больше лимита 50000.00 руб.`.
    Ровно `max` — можно.
  * `TrustedCustomerCheck(Set<CustomerId> trusted)` — доверенный клиент: остальные проверки пропускаются, заказ
    принят. Остальные клиенты идут дальше.
* В `OrderFlowConfig` — цепочка `PromoValidCheck` → `TrustedCustomerCheck` → `MaxTotalCheck(1 000 000 руб.)`;
  доверенных пока нет. Вывод `Main` прежний.

Пример: цепочка `PromoValidCheck` → `TrustedCustomerCheck({c-1})` → `MaxTotalCheck(50 000 руб.)`. Ноутбук
за 64 990 руб. с `ExpressDelivery` (итого 65490.00 руб.) от `c-1` принят, от `c-2` отклонён с сообщением
`Сумма 65490.00 руб. больше лимита 50000.00 руб.`. Заказ `c-1` с `NEWYEAR15` 1 января отклонён.

### Б2. Событие `OrderShipped` и баллы

* `app.OrderShipped(Order order)` — событие, реализует `OrderEvent`. `ShipOrder` — конструктор
  `(OrderRepository orders, OrderEvents events)`, публикует `OrderShipped`. Уведомление «передан в доставку» — подписчик,
  вывод `Main` прежний.
* `infra.LoyaltyPoints` — второй подписчик, конструктор `(Clock clock)`. За отправленный заказ клиенту начисляется
  1% суммы заказа (`Money.percent(1)`), с датой начисления.
* `Money balance(CustomerId customer)` — сумма начислений, которым меньше 365 дней: начисленное 10.12.2026 действует
  по 09.12.2027 включительно, 10.12.2027 сгорает. Клиент без начислений — `Money.ZERO`.

Пример: заказ на 65490.00 руб. отправлен 10.12.2026 → баланс `654.90 руб.`.

### Б3. Событие `OrderCancelled` и бухгалтерия

* `app.OrderCancelled(Order order, Money refund)` — событие, реализует `OrderEvent`. `CancelOrder` — конструктор
  `(OrderRepository orders, OrderEvents events)`, публикует `OrderCancelled`; `refund` считается как раньше.
* `RefundNotifier` с тремя пустыми методами удалите. Бухгалтерия — `infra.Accounting`, конструктор `(Clock clock)`,
  подписана только на `OrderCancelled`: при ненулевом возврате печатает
  `Возврат 3490.00 руб. по заказу ORD-1, 10.12.2026`; при нулевом — ничего.
* Клиент узнаёт об отмене от подписчика, который вызывает `notifier.orderCancelled`.
* Порядок строк при отмене — как раньше: сначала «Возврат …», потом «отменён». Он не должен зависеть от того,
  в каком порядке бины объявлены в конфигурации.

### Б4. Цепочка выбора канала

Сейчас `ConsoleNotifier` сам решает: заказ дороже 10 000 руб. — SMS, иначе письмо. Появляются новые правила.

* `infra.ChannelRule` — звено: `boolean deliver(Order order, String text)`; `true` — правило отправило сообщение,
  `false` — передаёт следующему.
* `ConsoleNotifier` — конструктор `(List<ChannelRule> rules)`: тексты `orderPlaced` и `orderShipped` идут по правилам
  по очереди до первого `true`; если не отправило ни одно — `IllegalStateException`. `orderPaid` и `orderCancelled`
  по-прежнему всегда письмом. Конструктор без параметров — прежние правила, вывод `Main` прежний.
* Правила в `infra`:
  * `SmsForLargeOrders(Money threshold)` — сумма больше `threshold`: `[SMS +79000000001] текст`.
  * `SmsForCustomers(Set<CustomerId> customers)` — клиент просил SMS: `[SMS ...]` при любой сумме.
  * `EmailRule` — всегда отправляет: `[EMAIL anna@example.ru] текст`.

Пример: правила `SmsForCustomers({c-2})` → `SmsForLargeOrders(10 000 руб.)` → `EmailRule`. Заказ Бориса (`c-2`)
на 3490 руб. — SMS, заказ Анны на 3490 руб. — письмо, заказ Анны на 65 490 руб. — SMS.
