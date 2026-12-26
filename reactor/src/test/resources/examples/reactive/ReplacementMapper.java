package io.github.joke.percolate.docs.reactive;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

// tag::mapper[]
@Mapper
public interface ReplacementMapper {

    @Map(target = "latest", source = "timeline.entries")
    @Map(target = "pinned", source = "timeline.pinned")
    Board map(Timeline timeline);

    // A sequence never becomes one value by itself.
    default Mono<String> latest(Flux<String> entries) {
        return entries.next();
    }

    // A Mono does not feed a Flux by itself.
    default Flux<String> pinned(Mono<String> pinned) {
        return pinned.flux();
    }
}
// end::mapper[]

// tag::model[]
final class Timeline {
    private final Flux<String> entries;
    private final Mono<String> pinned;

    Timeline(Flux<String> entries, Mono<String> pinned) {
        this.entries = entries;
        this.pinned = pinned;
    }

    public Flux<String> getEntries() {
        return entries;
    }

    public Mono<String> getPinned() {
        return pinned;
    }
}

final class Board {
    private final Mono<String> latest;
    private final Flux<String> pinned;

    Board(Mono<String> latest, Flux<String> pinned) {
        this.latest = latest;
        this.pinned = pinned;
    }

    public Mono<String> getLatest() {
        return latest;
    }

    public Flux<String> getPinned() {
        return pinned;
    }
}
// end::model[]
