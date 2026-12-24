package examples.nullness;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;

// tag::mapper[]
// No annotation and no @NullMarked: the nullness of every type here is unspecified.
@Mapper
public interface UnmarkedMapper {

    @Map(target = "number", source = "order.number")
    @Map(target = "skus", source = "order.items")
    Delivery map(Purchase order);

    default String toSku(Item item) {
        return item.getSku();
    }
}
// end::mapper[]

// tag::model[]
final class Item {
    String getSku() {
        return "sku";
    }
}

final class Purchase {
    String getNumber() {
        return "number";
    }

    List<Item> getItems() {
        return List.of();
    }
}

final class Delivery {
    Delivery(String number, List<String> skus) {}
}
// end::model[]
