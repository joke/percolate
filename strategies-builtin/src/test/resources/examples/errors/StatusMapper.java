package examples.errors;

import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface StatusMapper {

    Target map(Source source);

    enum Source {
        OPEN,
        PAUSED
    }

    enum Target {
        OPEN,
        CLOSED
    }
}
// end::mapper[]
