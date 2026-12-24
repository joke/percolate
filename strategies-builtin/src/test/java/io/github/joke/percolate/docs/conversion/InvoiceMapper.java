package io.github.joke.percolate.docs.conversion;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.math.BigDecimal;
import java.util.List;

// tag::mapper[]
@Mapper
public interface InvoiceMapper {

    @Map(target = "total", source = "invoice.total")
    @Map(target = "quantities", source = "invoice.quantities")
    @Map(target = "note", source = "invoice.note")
    InvoiceView map(Invoice invoice);

    default String describe(Object value) {
        return "value " + value;
    }

    // A StringBuilder is an Object and a CharSequence. This parameter is more specific, so this method wins.
    default String shorten(CharSequence text) {
        return text.subSequence(0, Math.min(text.length(), 10)).toString();
    }
}
// end::mapper[]

// tag::model[]
final class Invoice {
    public final BigDecimal total;
    public final List<Integer> quantities;
    public final StringBuilder note;

    Invoice(BigDecimal total, List<Integer> quantities, StringBuilder note) {
        this.total = total;
        this.quantities = quantities;
        this.note = note;
    }
}

final class InvoiceView {
    public final Number total;
    public final List<Number> quantities;
    public final String note;

    InvoiceView(Number total, List<Number> quantities, String note) {
        this.total = total;
        this.quantities = quantities;
        this.note = note;
    }
}
// end::model[]
