package io.github.joke.percolate.docs.usedmappers;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.time.LocalDate;

// tag::used[]
@Mapper
interface CustomerMapper {

    @Map(target = "name", source = "customer.name")
    CustomerView map(Customer customer);
}

class DateHelper {

    public String format(final LocalDate date) {
        return date.getDayOfMonth() + "." + date.getMonthValue() + "." + date.getYear();
    }
}
// end::used[]

// tag::mapper[]
@Mapper(uses = {CustomerMapper.class, DateHelper.class})
public interface OrderMapper {

    @Map(target = "customer", source = "order.customer")
    @Map(target = "date", source = "order.date")
    OrderView map(Order order);
}
// end::mapper[]

// tag::model[]
final class Order {
    private final Customer customer;
    private final LocalDate date;

    Order(Customer customer, LocalDate date) {
        this.customer = customer;
        this.date = date;
    }

    public Customer getCustomer() {
        return customer;
    }

    public LocalDate getDate() {
        return date;
    }
}

final class Customer {
    private final String name;

    Customer(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}

final class OrderView {
    private final CustomerView customer;
    private final String date;

    OrderView(CustomerView customer, String date) {
        this.customer = customer;
        this.date = date;
    }

    public CustomerView getCustomer() {
        return customer;
    }

    public String getDate() {
        return date;
    }
}

final class CustomerView {
    private final String name;

    CustomerView(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
// end::model[]
