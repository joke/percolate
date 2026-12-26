package io.github.joke.percolate.docs.conversion;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

// tag::mapper[]
@Mapper
public interface ProductMapper {

    // Both methods turn a UUID into a String. `using` selects one of them.
    @Map(target = "id", source = "product.id", using = "shortId")
    // The types are equal, so only `using` makes percolate call a method.
    @Map(target = "name", source = "product.name", using = "upper")
    // A method for the complete list, not for each element.
    @Map(target = "tags", source = "product.tags", using = "sorted")
    ProductView map(Product product);

    default String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }

    default String longId(UUID id) {
        return id.toString();
    }

    default String upper(String text) {
        return text.toUpperCase(Locale.ROOT);
    }

    default List<String> sorted(List<String> tags) {
        return tags.stream().sorted().collect(Collectors.toList());
    }
}
// end::mapper[]

// tag::model[]
final class Product {
    public final UUID id;
    public final String name;
    public final List<String> tags;

    Product(UUID id, String name, List<String> tags) {
        this.id = id;
        this.name = name;
        this.tags = tags;
    }
}

final class ProductView {
    public final String id;
    public final String name;
    public final List<String> tags;

    ProductView(String id, String name, List<String> tags) {
        this.id = id;
        this.name = name;
        this.tags = tags;
    }
}
// end::model[]
