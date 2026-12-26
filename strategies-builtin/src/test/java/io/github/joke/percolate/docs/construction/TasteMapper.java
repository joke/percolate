package io.github.joke.percolate.docs.construction;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface TasteMapper {

    @Map(target = "name", source = "person.name")
    @Map(target = "age", source = "person.age")
    Summary map(PersonDto person);
}
// end::mapper[]
