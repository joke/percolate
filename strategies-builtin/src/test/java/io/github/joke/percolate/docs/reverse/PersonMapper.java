package io.github.joke.percolate.docs.reverse;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;
import io.github.joke.percolate.Reverse;
import java.time.LocalDate;

// tag::mapper[]
@Mapper
public interface PersonMapper {

    @MapAll(source = "person")
    @Map(target = "surname", source = "person.lastName")
    @Map(target = "city", source = "person.address.city")
    @Map(target = "birthday", source = "person.born", format = "dd.MM.yyyy")
    @Map(target = "kind", constant = "person")
    PersonDto toDto(Person person);

    @Reverse
    Person fromDto(PersonDto dto);
}
// end::mapper[]

// tag::model[]
record Person(String firstName, String lastName, LocalDate born, Address address) {}

record Address(String city) {}

record PersonDto(String firstName, String surname, String birthday, String city, String kind) {}
// end::model[]
