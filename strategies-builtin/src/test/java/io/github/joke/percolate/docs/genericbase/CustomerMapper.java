package io.github.joke.percolate.docs.genericbase;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::base[]
interface ViewMapper<S, T> {

    @Map(target = "name", source = "source.name")
    T toView(S source);
}
// end::base[]

// tag::mapper[]
@Mapper
public interface CustomerMapper extends ViewMapper<Customer, CustomerView> {}
// end::mapper[]

// tag::model[]
final class Customer {
    private final String name;

    Customer(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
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
