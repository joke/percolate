package io.github.joke.percolate.docs.mapall;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface DeliveryMapper {

    // Both sources have an id. The @Map says which one is meant.
    @MapAll(source = "customer")
    @MapAll(source = "shipping")
    @Map(target = "id", source = "customer.id")
    Delivery map(Customer customer, Shipping shipping);
}
// end::mapper[]

// tag::model[]
final class Customer {
    private final String id;
    private final String name;

    Customer(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}

final class Shipping {
    private final String id;
    private final String city;

    Shipping(String id, String city) {
        this.id = id;
        this.city = city;
    }

    public String getId() {
        return id;
    }

    public String getCity() {
        return city;
    }
}

final class Delivery {
    private final String id;
    private final String name;
    private final String city;

    Delivery(String id, String name, String city) {
        this.id = id;
        this.name = name;
        this.city = city;
    }

    String getId() {
        return id;
    }

    String getName() {
        return name;
    }

    String getCity() {
        return city;
    }
}
// end::model[]
