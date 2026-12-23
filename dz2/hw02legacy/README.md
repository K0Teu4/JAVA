# hw02legacy. Стартовый код ДЗ2, задача 6

Унаследованный `ReturnReminder`: правила напоминаний — в javadoc класса. Внутри `run()` — `LocalDate.now()`,
одиночка `RentalDatabase` и `new SmtpMailer(...)`, поэтому тестов нет. Условие — в [hw02/README.md](../hw02/README.md).

## Запуск

```shell
./mvnw -pl hw02legacy test
```

`ReturnReminderTest` выключен (`@Disabled`) — снимите, когда тест сможет пройти.
