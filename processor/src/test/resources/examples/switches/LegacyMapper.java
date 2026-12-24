package examples.switches;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface LegacyMapper {

    @Map(target = "id", source = "order.id")
    @LegacyNonNull
    LegacyView map(@LegacyNonNull LegacyOrder order);
}
// end::mapper[]

// tag::model[]
final class LegacyOrder {
    private final String id;

    LegacyOrder(String id) {
        this.id = id;
    }

    @LegacyNonNull
    public String getId() {
        return id;
    }
}

final class LegacyView {
    private final String id;

    LegacyView(@LegacyNonNull String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }
}
// end::model[]
