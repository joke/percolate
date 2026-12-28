package io.github.joke.percolate.docs.merging;

import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface CustomerMapper {

    @MapAll(source = "patch", over = "current")
    Customer apply(Customer current, CustomerPatch patch);
}
// end::mapper[]

// tag::model[]
final class Customer {
    private final String id;
    private final long version;
    private final String firstName;
    private final @Nullable String lastName;

    Customer(String id, long version, String firstName, @Nullable String lastName) {
        this.id = id;
        this.version = version;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public String getId() {
        return id;
    }

    public long getVersion() {
        return version;
    }

    public String getFirstName() {
        return firstName;
    }

    public @Nullable String getLastName() {
        return lastName;
    }
}

final class CustomerPatch {
    private final String firstName;
    private final @Nullable String lastName;

    CustomerPatch(String firstName, @Nullable String lastName) {
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public String getFirstName() {
        return firstName;
    }

    public @Nullable String getLastName() {
        return lastName;
    }
}
// end::model[]
