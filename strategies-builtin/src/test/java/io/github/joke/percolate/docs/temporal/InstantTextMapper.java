package io.github.joke.percolate.docs.temporal;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.time.Instant;

// tag::mapper[]
@Mapper
public interface InstantTextMapper {

    // A pattern for an Instant also uses the zone. An offset in the text wins over it.
    @Map(target = "", source = "text", format = "yyyy-MM-dd HH:mm[XXX]", zone = "Europe/Berlin")
    Instant parseInstant(String text);

    @Map(target = "", source = "timestamp", format = "yyyy-MM-dd HH:mm[XXX]", zone = "Europe/Berlin")
    String formatInstant(Instant timestamp);
}
// end::mapper[]
