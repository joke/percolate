package io.github.joke.percolate.docs.textconversion;

import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Locale;
import java.util.UUID;

// tag::mapper[]
@Mapper
public interface ProductImportMapper {

    @MapAll(source = "row")
    Product read(ProductRow row);

    @MapAll(source = "product")
    ProductRow write(Product product);

    @MapAll(source = "count")
    StockTotal total(StockCount count);

    // A method for the pair of types wins. It is used for the id of a row.
    default UUID id(String text) {
        return UUID.fromString(text.trim());
    }
}
// end::mapper[]

// tag::model[]
enum Status {
    ACTIVE,
    RETIRED
}

final class ProductRow {
    public final String id;
    public final String quantity;
    public final String price;
    public final String status;
    public final String language;

    ProductRow(String id, String quantity, String price, String status, String language) {
        this.id = id;
        this.quantity = quantity;
        this.price = price;
        this.status = status;
        this.language = language;
    }
}

final class Product {
    public final UUID id;
    public final int quantity;
    public final BigDecimal price;
    public final Status status;
    public final Locale language;

    Product(UUID id, int quantity, BigDecimal price, Status status, Locale language) {
        this.id = id;
        this.quantity = quantity;
        this.price = price;
        this.status = status;
        this.language = language;
    }
}

final class StockCount {
    public final int items;
    public final float weight;

    StockCount(int items, float weight) {
        this.items = items;
        this.weight = weight;
    }
}

final class StockTotal {
    public final BigInteger items;
    public final BigDecimal weight;

    StockTotal(BigInteger items, BigDecimal weight) {
        this.items = items;
        this.weight = weight;
    }
}
// end::model[]
