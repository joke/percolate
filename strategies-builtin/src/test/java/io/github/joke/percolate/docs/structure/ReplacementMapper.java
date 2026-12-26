package io.github.joke.percolate.docs.structure;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface ReplacementMapper {

    @Map(target = "lengths", source = "draft.words")
    @Map(target = "day", source = "draft.created")
    Post map(Draft draft);

    // A null list for a list that is not null.
    default List<Integer> orEmpty(@Nullable List<String> words) {
        return words == null ? List.of() : words.stream().map(String::length).collect(Collectors.toList());
    }

    // A pair that percolate converted through a String.
    default LocalDate day(OffsetDateTime created) {
        return created.toLocalDate();
    }
}
// end::mapper[]

// tag::model[]
final class Draft {
    private final @Nullable List<String> words;
    private final OffsetDateTime created;

    Draft(@Nullable List<String> words, OffsetDateTime created) {
        this.words = words;
        this.created = created;
    }

    public @Nullable List<String> getWords() {
        return words;
    }

    public OffsetDateTime getCreated() {
        return created;
    }
}

final class Post {
    private final List<Integer> lengths;
    private final LocalDate day;

    Post(List<Integer> lengths, LocalDate day) {
        this.lengths = lengths;
        this.day = day;
    }

    public List<Integer> getLengths() {
        return lengths;
    }

    public LocalDate getDay() {
        return day;
    }
}
// end::model[]
