package examples.used;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.time.LocalDate;

// tag::mapper[]
@Mapper(uses = DateHelper.class)
public interface OrderMapper {

    @Map(target = "date", source = "order.date")
    OrderView map(Order order);
}
// end::mapper[]

class DateHelper {
    public String format(final LocalDate date) {
        return date.toString();
    }
}

class Order {
    public LocalDate getDate() {
        return LocalDate.EPOCH;
    }
}

class OrderView {
    OrderView(final String date) {}
}
