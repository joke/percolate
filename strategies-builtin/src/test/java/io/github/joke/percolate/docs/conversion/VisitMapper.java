package io.github.joke.percolate.docs.conversion;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import io.github.joke.percolate.OnlyByName;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface VisitMapper {

    @Map(target = "count", source = "visit.count")
    @Map(target = "user", source = "visit.name", using = "find")
    VisitView map(Visit visit);

    // A general helper. Only `using` calls it.
    @OnlyByName
    default @Nullable Long find(Object key) {
        return "admin".equals(key) ? 1L : null;
    }
}
// end::mapper[]

// tag::model[]
final class Visit {
    public final int count;
    public final String name;

    Visit(int count, String name) {
        this.count = count;
        this.name = name;
    }
}

final class VisitView {
    public final long count;
    public final @Nullable Long user;

    VisitView(long count, @Nullable Long user) {
        this.count = count;
        this.user = user;
    }
}
// end::model[]
