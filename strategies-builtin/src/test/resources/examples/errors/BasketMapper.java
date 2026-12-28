package examples.errors;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;

// tag::mapper[]
@Mapper
public interface BasketMapper {

    @Map(target = "items", source = "cart.items")
    Basket map(Cart cart);

    class Product {}

    record Item(String name, String product) {}

    record Position(String name, Product product) {}

    record Cart(List<Item> items) {}

    record Basket(List<Position> items) {}
}
// end::mapper[]
