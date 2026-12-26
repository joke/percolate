package io.github.joke.percolate.docs.mapall;

import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface ProfileMapper {

    // The second declaration fills the nested object from a second source path.
    @MapAll(source = "account")
    @MapAll(target = "address", source = "account.home")
    Profile map(Account account);
}
// end::mapper[]

// tag::model[]
final class Account {
    private final String login;
    private final Home home;

    Account(String login, Home home) {
        this.login = login;
        this.home = home;
    }

    public String getLogin() {
        return login;
    }

    public Home getHome() {
        return home;
    }
}

final class Home {
    private final String street;
    private final String city;

    Home(String street, String city) {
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

final class Profile {
    private final String login;
    private final Address address;

    Profile(String login, Address address) {
        this.login = login;
        this.address = address;
    }

    String getLogin() {
        return login;
    }

    Address getAddress() {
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

    String getStreet() {
        return street;
    }

    String getCity() {
        return city;
    }
}
// end::model[]
