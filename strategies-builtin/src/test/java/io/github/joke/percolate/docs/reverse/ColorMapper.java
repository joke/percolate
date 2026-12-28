package io.github.joke.percolate.docs.reverse;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapEnum;
import io.github.joke.percolate.Mapper;
import io.github.joke.percolate.Reverse;

// tag::mapper[]
@Mapper
public interface ColorMapper {

    @MapEnum(source = "GREY", target = "GRAY")
    @MapEnum(source = "CRIMSON", target = "RED")
    Color toColor(Colour colour);

    // CRIMSON and RED both become RED, so the reverse says which one it takes.
    @Reverse("toColor")
    @MapEnum(source = "RED", target = "RED")
    Colour fromColor(Color color);

    @Map(target = "title", source = "book.name", using = "quote")
    Label toLabel(Book book);

    // A method cannot be reversed, so the reverse declares this property itself.
    @Reverse
    @Map(target = "name", source = "label.title", using = "unquote")
    Book fromLabel(Label label);

    default String quote(String text) {
        return "'" + text + "'";
    }

    default String unquote(String text) {
        return text.substring(1, text.length() - 1);
    }
}
// end::mapper[]

// tag::model[]
enum Colour {
    GREY,
    CRIMSON,
    RED
}

enum Color {
    GRAY,
    RED
}

record Book(String name) {}

record Label(String title) {}
// end::model[]
