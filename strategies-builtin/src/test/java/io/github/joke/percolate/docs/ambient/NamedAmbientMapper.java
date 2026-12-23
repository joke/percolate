package io.github.joke.percolate.docs.ambient;

import io.github.joke.percolate.Ambient;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::named-ambient-mapper[]
@Mapper
public interface NamedAmbientMapper {

    @Map(source = "prefix")
    String label(Integer number, @Ambient String prefix);
}
// end::named-ambient-mapper[]
