package io.github.joke.percolate.docs.genericbean;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.ArrayList;
import java.util.List;

// tag::mapper[]
@Mapper
public interface OrderMapper {

    @Map(target = "id", source = "order.id")
    @Map(target = "reference", source = "order.reference")
    OrderView view(Order order);

    @Map(target = "items", source = "page.items")
    Page<OrderView> page(Page<Order> page);
}
// end::mapper[]

// tag::model[]
class Entity<I> {
    private final I id;

    Entity(I id) {
        this.id = id;
    }

    public I getId() {
        return id;
    }
}

final class Order extends Entity<Long> {
    private final String reference;

    Order(long id, String reference) {
        super(id);
        this.reference = reference;
    }

    public String getReference() {
        return reference;
    }
}

final class OrderView {
    private final long id;
    private final String reference;

    OrderView(long id, String reference) {
        this.id = id;
        this.reference = reference;
    }

    public long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }
}

final class Page<T> {
    private List<T> items = new ArrayList<>();

    public List<T> getItems() {
        return items;
    }

    public void setItems(List<T> items) {
        this.items = items;
    }
}
// end::model[]
