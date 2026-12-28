package examples.errors;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface OrderMapper {

    @Map(target = "total.amount", source = "request.total.amount")
    OrderMapper.Order map(Request request);

    class Money {}

    record Total(Money amount) {}

    record Order(Total total) {}

    record Line(String amount) {}

    record Request(Line total) {}
}
// end::mapper[]
