package io.github.joke.percolate.docs.nested;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface ContactMapper {

    // A person can be without an address, so `city` can be null.
    @Map(target = "city", source = "person.address.city")
    Contact map(Person person);
}
// end::mapper[]

// tag::model[]
final class Person {
    private final @Nullable Address address;

    Person(@Nullable Address address) {
        this.address = address;
    }

    public @Nullable Address getAddress() {
        return address;
    }
}

final class Contact {
    private final @Nullable String city;

    Contact(@Nullable String city) {
        this.city = city;
    }

    public @Nullable String getCity() {
        return city;
    }
}
// end::model[]
