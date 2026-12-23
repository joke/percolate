package io.github.joke.percolate.docs.ambient;

import io.github.joke.percolate.Ambient;
import io.github.joke.percolate.Mapper;

// tag::prefix-mapper[]
@Mapper
public interface PrefixMapper {

    String label(Integer number, @Ambient String prefix);

    default String withPrefix(Integer number, @Ambient String prefix) {
        return prefix + number;
    }
}
// end::prefix-mapper[]
