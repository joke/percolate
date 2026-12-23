package io.github.joke.percolate.docs.multiparameter;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;

// tag::namedsource-mapper[]
@Mapper
public interface NamedSourceMapper {

    @Map(source = "current")
    List<String> names(List<Person> current, List<Person> previous);

    default String name(Person person) {
        return person.getName();
    }
}
// end::namedsource-mapper[]
