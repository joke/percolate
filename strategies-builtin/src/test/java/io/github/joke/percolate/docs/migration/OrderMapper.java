package io.github.joke.percolate.docs.migration;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface OrderMapper {

    @Map(target = "notes", source = "form.notes")
    @Map(target = "quantities", source = "form.quantities")
    @Map(target = "prices", source = "form.prices")
    @Map(target = "codes", source = "form.codes")
    @Map(target = "customer", source = "form.customer")
    Order map(OrderForm form);

    // Elements that can be null for a target without null.
    default List<String> withoutNull(List<@Nullable String> notes) {
        return notes.stream().filter(Objects::nonNull).collect(Collectors.toList());
    }

    // Inner lists that can be null for one flat list.
    default List<Integer> flat(List<@Nullable List<Integer>> quantities) {
        return quantities.stream()
                .flatMap(inner -> inner == null ? Stream.empty() : inner.stream())
                .collect(Collectors.toList());
    }

    // The nullness of the values is different, and percolate does not convert the values of a Map.
    default java.util.Map<String, Integer> known(java.util.Map<String, @Nullable Integer> prices) {
        final var known = new LinkedHashMap<String, Integer>();
        prices.forEach((name, price) -> {
            if (price != null) {
                known.put(name, price);
            }
        });
        return known;
    }

    // The target gets the list of the source and not a copy, as before 2.0.0.
    default List<Code> same(List<Code> codes) {
        return codes;
    }

    // Object accepts each source, also an Optional ...
    default String text(Object value) {
        return value.toString();
    }

    // ... thus this method has the more specific parameter.
    default String present(Optional<String> value) {
        return value.orElseThrow();
    }
}
// end::mapper[]

// tag::model[]
final class Code {}

final class OrderForm {
    private final List<@Nullable String> notes;
    private final List<@Nullable List<Integer>> quantities;
    private final java.util.Map<String, @Nullable Integer> prices;
    private final List<Code> codes;
    private final Optional<String> customer;

    OrderForm(
            List<@Nullable String> notes,
            List<@Nullable List<Integer>> quantities,
            java.util.Map<String, @Nullable Integer> prices,
            List<Code> codes,
            Optional<String> customer) {
        this.notes = notes;
        this.quantities = quantities;
        this.prices = prices;
        this.codes = codes;
        this.customer = customer;
    }

    public List<@Nullable String> getNotes() {
        return notes;
    }

    public List<@Nullable List<Integer>> getQuantities() {
        return quantities;
    }

    public java.util.Map<String, @Nullable Integer> getPrices() {
        return prices;
    }

    public List<Code> getCodes() {
        return codes;
    }

    public Optional<String> getCustomer() {
        return customer;
    }
}

final class Order {
    final List<String> notes;
    final List<Integer> quantities;
    final java.util.Map<String, Integer> prices;
    final List<Code> codes;
    final String customer;

    Order(
            List<String> notes,
            List<Integer> quantities,
            java.util.Map<String, Integer> prices,
            List<Code> codes,
            String customer) {
        this.notes = notes;
        this.quantities = quantities;
        this.prices = prices;
        this.codes = codes;
        this.customer = customer;
    }
}
// end::model[]
