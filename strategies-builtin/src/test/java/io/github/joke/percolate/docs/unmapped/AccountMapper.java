package io.github.joke.percolate.docs.unmapped;

import io.github.joke.percolate.Ignore;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import io.github.joke.percolate.Unmapped;

// tag::mapper[]
@Mapper
@Unmapped(source = Unmapped.Level.ERROR)
public interface AccountMapper {

    @Map(target = "login", source = "user.name")
    @Ignore(source = "user.password")
    Account map(User user);
}
// end::mapper[]

// tag::model[]
final class User {
    private final String name;
    private final String password;

    User(String name, String password) {
        this.name = name;
        this.password = password;
    }

    public String getName() {
        return name;
    }

    public String getPassword() {
        return password;
    }
}

final class Account {
    private final String login;

    Account(String login) {
        this.login = login;
    }

    String getLogin() {
        return login;
    }
}
// end::model[]
