package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.util.Set;
public final class TrustedCustomerCheck implements OrderCheck {
    private final Set<CustomerId> trusted;
    public TrustedCustomerCheck(Set<CustomerId> trusted) { this.trusted = Set.copyOf(trusted); }
    @Override public void check(Order order, OrderCheckChain chain) {
        if (!trusted.contains(order.customer().id())) chain.proceed(order);
    }
}
