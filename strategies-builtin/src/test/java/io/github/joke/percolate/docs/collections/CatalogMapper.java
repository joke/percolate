package io.github.joke.percolate.docs.collections;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.LinkedHashMap;
import java.util.SortedMap;
import java.util.stream.Collectors;

// tag::mapper[]
@Mapper
public interface CatalogMapper {

    // Each key and each value is converted on its own. SortedMap gives a TreeMap.
    SortedMap<Integer, Label> byNumber(java.util.Map<String, Product> products);

    @Map(target = "name", source = "product.name")
    Label toLabel(Product product);

    // The stock of an order is converted to numbers, and `summed` adds the counts of equal numbers.
    @Map(target = "counts", source = "delivery.counts")
    Stock toStock(Delivery delivery);

    // Percolate would let the last entry win. A method for the complete map decides instead.
    default java.util.Map<Integer, Integer> summed(java.util.Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .collect(Collectors.toMap(
                        entry -> Integer.valueOf(entry.getKey()),
                        java.util.Map.Entry::getValue,
                        Integer::sum,
                        LinkedHashMap::new));
    }
}
// end::mapper[]

// tag::model[]
final class Product {
    private final String name;

    Product(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}

final class Label {
    private final String name;

    Label(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}

final class Delivery {
    private final java.util.Map<String, Integer> counts;

    Delivery(java.util.Map<String, Integer> counts) {
        this.counts = counts;
    }

    public java.util.Map<String, Integer> getCounts() {
        return counts;
    }
}

final class Stock {
    private final java.util.Map<Integer, Integer> counts;

    Stock(java.util.Map<Integer, Integer> counts) {
        this.counts = counts;
    }

    public java.util.Map<Integer, Integer> getCounts() {
        return counts;
    }
}
// end::model[]
