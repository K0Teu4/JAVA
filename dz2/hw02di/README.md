# hw02di. Стартовый код ДЗ2, дополнительное задание

Каркас своего контейнера: аннотации `@Bean` и `@Prototype`, интерфейс `BeanPostProcessor` готовы,
методы `MiniContext` бросают `UnsupportedOperationException("TODO")`. Условие — в [hw02/README.md](../hw02/README.md).

## Запуск

```shell
./mvnw -pl hw02di test
```

`MiniContextExampleTest` выключен (`@Disabled`) — снимите, когда появится реализация.
