package io.github.joke.percolate.docs.merging;

import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface AddressMapper {

    @MapAll(source = "current")
    @MapAll(target = "address", source = "patch")
    Contact apply(Contact current, AddressPatch patch);
}
// end::mapper[]

// tag::model[]
final class Contact {
    private final String id;
    private final String name;
    private final Address address;

    Contact(String id, String name, Address address) {
        this.id = id;
        this.name = name;
        this.address = address;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Address getAddress() {
        return address;
    }
}

final class Address {
    private final String street;
    private final String city;

    Address(String street, String city) {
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

final class AddressPatch {
    private final String street;
    private final String city;

    AddressPatch(String street, String city) {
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
