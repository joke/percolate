// tag::mapper[]
package examples.extending;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

@Mapper
public interface PriceMapper {

    @Map(target = "total", source = "order.total")
    @Map(target = "paid", source = "order.paid")
    @Map(target = "fee", constant = "5 EUR")
    Receipt map(Order order);
}
// end::mapper[]
