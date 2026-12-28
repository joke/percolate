package io.github.joke.percolate.docs.merging;

import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface OfficeMapper {

    @MapAll(source = "current")
    @MapAll(target = "office", source = "patch", over = "current.office")
    Branch apply(Branch current, OfficePatch patch);
}
// end::mapper[]

// tag::model[]
final class Branch {
    private final String name;
    private final Office office;

    Branch(String name, Office office) {
        this.name = name;
        this.office = office;
    }

    public String getName() {
        return name;
    }

    public Office getOffice() {
        return office;
    }
}

final class Office {
    private final String street;
    private final String city;
    private final String country;

    Office(String street, String city, String country) {
        this.street = street;
        this.city = city;
        this.country = country;
    }

    public String getStreet() {
        return street;
    }

    public String getCity() {
        return city;
    }

    public String getCountry() {
        return country;
    }
}

final class OfficePatch {
    private final String street;
    private final String city;

    OfficePatch(String street, String city) {
        this.street = street;
        this.city = city;
    }

    public String getStreet() {
        return street;
    }

    public String getCity() {
        return city;
    }
}
// end::model[]
