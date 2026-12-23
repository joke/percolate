package io.github.joke.percolate.docs.optionals;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface PreferencesMapper {

    // wrap: a plain (possibly-null) source scalar becomes an Optional target — Optional.ofNullable.
    Optional<String> wrapBio(@Nullable String bio);

    // unwrap into a non-null target: an empty Optional needs a default — Optional.orElse("anonymous").
    @Map(source = "handle", defaultValue = "anonymous")
    String unwrapHandle(Optional<String> handle);

    // unwrap into a nullable target: an empty Optional gives null — Optional.orElse(null).
    @Nullable
    String unwrapNickname(Optional<String> nickname);
}
// end::mapper[]
