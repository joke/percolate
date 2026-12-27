package io.github.joke.percolate.docs.collections;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;

// tag::mapper[]
@Mapper
public interface PlaylistMapper {

    @Map(target = "titles", source = "playlist.titles")
    @Map(target = "drafts", source = "playlist.titles")
    @Map(target = "sides", source = "playlist.sides")
    PlaylistView map(Playlist playlist);
}
// end::mapper[]

final class Playlist {
    private final List<String> titles;
    private final List<List<String>> sides;

    Playlist(List<String> titles, List<List<String>> sides) {
        this.titles = titles;
        this.sides = sides;
    }

    public List<String> getTitles() {
        return titles;
    }

    public List<List<String>> getSides() {
        return sides;
    }
}

final class PlaylistView {
    final @Unmodifiable List<String> titles;
    final List<String> drafts;
    final List<@Unmodifiable List<String>> sides;

    PlaylistView(@Unmodifiable List<String> titles, List<String> drafts, List<@Unmodifiable List<String>> sides) {
        this.titles = titles;
        this.drafts = drafts;
        this.sides = sides;
    }
}
