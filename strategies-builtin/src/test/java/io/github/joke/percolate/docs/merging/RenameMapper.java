package io.github.joke.percolate.docs.merging;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface RenameMapper {

    @MapAll(source = "patch", over = "current")
    @Map(target = "lastName", source = "patch.surname")
    Customer apply(Customer current, RenamePatch patch);
}
// end::mapper[]

// tag::model[]
final class RenamePatch {
    private final String firstName;
    private final @Nullable String surname;

    RenamePatch(String firstName, @Nullable String surname) {
        this.firstName = firstName;
        this.surname = surname;
    }

    public String getFirstName() {
        return firstName;
    }

    public @Nullable String getSurname() {
        return surname;
    }
}
// end::model[]
