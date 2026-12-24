package io.github.joke.percolate.docs.collections;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Set;

// tag::mapper[]
@Mapper
public interface ShelfMapper {

    @Map(target = "titles", source = "shelf.titles")
    @Map(target = "genres", source = "shelf.genres")
    @Map(target = "stock", source = "shelf.stock")
    @Map(target = "codes", source = "shelf.codes")
    ShelfView map(Shelf shelf);
}
// end::mapper[]

// tag::sharing[]
@Mapper
interface SharingShelfMapper {

    @Map(target = "titles", source = "shelf.titles")
    @Map(target = "genres", source = "shelf.genres")
    @Map(target = "stock", source = "shelf.stock")
    @Map(target = "codes", source = "shelf.codes")
    ShelfView map(Shelf shelf);

    // Percolate calls this method instead of the copy, so the target shares the list with the source.
    default List<String> share(List<String> titles) {
        return titles;
    }
}
// end::sharing[]

final class Shelf {
    private final List<String> titles;
    private final Set<String> genres;
    private final java.util.Map<String, Integer> stock;
    private final int[] codes;

    Shelf(List<String> titles, Set<String> genres, java.util.Map<String, Integer> stock, int... codes) {
        this.titles = titles;
        this.genres = genres;
        this.stock = stock;
        this.codes = codes;
    }

    public List<String> getTitles() {
        return titles;
    }

    public Set<String> getGenres() {
        return genres;
    }

    public java.util.Map<String, Integer> getStock() {
        return stock;
    }

    public int[] getCodes() {
        return codes;
    }
}

final class ShelfView {
    private final List<String> titles;
    private final Set<String> genres;
    private final java.util.Map<String, Integer> stock;
    private final int[] codes;

    ShelfView(List<String> titles, Set<String> genres, java.util.Map<String, Integer> stock, int... codes) {
        this.titles = titles;
        this.genres = genres;
        this.stock = stock;
        this.codes = codes;
    }

    public List<String> getTitles() {
        return titles;
    }

    public Set<String> getGenres() {
        return genres;
    }

    public java.util.Map<String, Integer> getStock() {
        return stock;
    }

    public int[] getCodes() {
        return codes;
    }
}
