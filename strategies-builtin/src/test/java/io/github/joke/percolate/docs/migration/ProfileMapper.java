package io.github.joke.percolate.docs.migration;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
// Code without null marking. Before 2.0.0, each of these targets got null for an absent source.
@Mapper
@NullUnmarked
public interface ProfileMapper {

    // The target says @Nullable.
    @Map(target = "nickname", source = "form.nickname")
    // A default replaces the absent value.
    @Map(target = "country", source = "form.country", defaultValue = "unknown")
    // A method that accepts null converts the absent value.
    @Map(target = "title", source = "form.title")
    // An Optional for a target that says @Nullable.
    @Map(target = "website", source = "form.website")
    // A list that permits null elements.
    @Map(target = "aliases", source = "form.aliases")
    Profile map(ProfileForm form);

    default Title titleOf(@Nullable String title) {
        return new Title(title == null ? "" : title);
    }
}
// end::mapper[]

// tag::model[]
@NullUnmarked
final class Title {
    final String text;

    Title(String text) {
        this.text = text;
    }
}

@NullUnmarked
final class ProfileForm {
    private final @Nullable String nickname;
    private final @Nullable String country;
    private final @Nullable String title;
    private final Optional<String> website;
    private final List<Optional<String>> aliases;

    ProfileForm(
            @Nullable String nickname,
            @Nullable String country,
            @Nullable String title,
            Optional<String> website,
            List<Optional<String>> aliases) {
        this.nickname = nickname;
        this.country = country;
        this.title = title;
        this.website = website;
        this.aliases = aliases;
    }

    public @Nullable String getNickname() {
        return nickname;
    }

    public @Nullable String getCountry() {
        return country;
    }

    public @Nullable String getTitle() {
        return title;
    }

    public Optional<String> getWebsite() {
        return website;
    }

    public List<Optional<String>> getAliases() {
        return aliases;
    }
}

@NullUnmarked
final class Profile {
    final String nickname;
    final String country;
    final Title title;
    final String website;
    final List<String> aliases;

    Profile(
            @Nullable String nickname,
            String country,
            Title title,
            @Nullable String website,
            List<@Nullable String> aliases) {
        this.nickname = nickname;
        this.country = country;
        this.title = title;
        this.website = website;
        this.aliases = aliases;
    }
}
// end::model[]
