# hw02web. Стартовый код ДЗ2, задача 4

Сервлет заказов `OrdersServlet` (`GET /orders/{id}`). Servlet API подключён как `provided` — его даёт контейнер
сервлетов; в тестах запрос и ответ — `MockHttpServletRequest` и `MockHttpServletResponse` из `spring-test`,
цепочка — `MockFilterChain`. Пример — `OrdersServletTest`. Условие — в [hw02/README.md](../hw02/README.md).

## Запуск

```shell
./mvnw -pl hw02web test
```
