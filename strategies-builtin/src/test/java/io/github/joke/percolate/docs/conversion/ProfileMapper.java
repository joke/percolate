package io.github.joke.percolate.docs.conversion;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface ProfileMapper {

    // No `source`: each parameter of `label` gets the parameter of `map` with the same name.
    @Map(target = "name", source = "account.name")
    @Map(target = "label", using = "label")
    ProfileView map(Account account, Settings settings);

    // The order of the parameters does not matter.
    default String label(Settings settings, Account account) {
        return account.name + " (" + settings.language + ")";
    }
}
// end::mapper[]

// tag::model[]
final class Account {
    public final String name;

    Account(String name) {
        this.name = name;
    }
}

final class Settings {
    public final String language;

    Settings(String language) {
        this.language = language;
    }
}

final class ProfileView {
    public final String name;
    public final String label;

    ProfileView(String name, String label) {
        this.name = name;
        this.label = label;
    }
}
// end::model[]
