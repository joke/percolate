package io.github.joke.percolate.spi;

import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.Value;

import static io.github.joke.percolate.spi.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.Premise.Kind.FROM;
import static io.github.joke.percolate.spi.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.Premise.Kind.NAMED;
import static io.github.joke.percolate.spi.Premise.Kind.PRESENT;
import static io.github.joke.percolate.spi.Premise.Kind.SOURCE;
import static io.github.joke.percolate.spi.Premise.Kind.TEXT;
import static lombok.AccessLevel.PRIVATE;

/** One value that a {@link Rule} needs, and the way to get it. */
@Value
@AllArgsConstructor(access = PRIVATE)
public class Premise {

    public enum Kind {
        /** From the source of the goal. The source itself is used if it fits. */
        FROM,
        /** The source of the goal itself, and nothing that is made from it. */
        SOURCE,
        /** For each element of an operand, thus under a lambda. */
        EACH,
        /** For the content of a source that can be absent, thus under a lambda. It is still the declared target. */
        PRESENT,
        /** The ambient value that has a name. */
        NAMED,
        /** The declared member of the target. */
        MEMBER,
        /** A value that is made from a text that the author wrote, such as a default. */
        TEXT
    }

    Kind kind;

    /** The name under which the code of the rule reads the value. */
    String name;

    TypeUse type;

    /** The type of the lambda variable for {@code EACH} and {@code PRESENT}, or of the text for {@code TEXT}. */
    Optional<TypeUse> variable;

    /** The name of the ambient value for {@code NAMED}, or the text for {@code TEXT}. */
    String key;

    /** Whether the code of the rule makes the value only later, in a lambda of its own. */
    boolean deferred;

    public static Premise from(final TypeUse type) {
        return from("value", type);
    }

    public static Premise from(final String name, final TypeUse type) {
        return new Premise(FROM, name, type, Optional.empty(), "", false);
    }

    public static Premise source(final TypeUse type) {
        return new Premise(SOURCE, "source", type, Optional.empty(), "", false);
    }

    public static Premise each(final TypeUse element, final TypeUse target) {
        return new Premise(EACH, "element", target, Optional.of(element), "", false);
    }

    public static Premise present(final TypeUse content, final TypeUse target) {
        return new Premise(PRESENT, "content", target, Optional.of(content), "", false);
    }

    public static Premise named(final String name, final TypeUse type, final String key) {
        return new Premise(NAMED, name, type, Optional.empty(), key, false);
    }

    public static Premise member(final String name, final TypeUse type) {
        return new Premise(MEMBER, name, type, Optional.empty(), "", false);
    }

    /** A value of the type {@code target} that is made from {@code text}, a text of the type {@code string}. */
    public static Premise text(final String name, final TypeUse string, final TypeUse target, final String text) {
        return new Premise(TEXT, name, target, Optional.of(string), text, false);
    }

    /**
     * This premise for code that evaluates the value in a lambda. A method with a checked exception cannot give such a
     * value.
     */
    public Premise deferred() {
        return new Premise(kind, name, type, variable, key, true);
    }

    /** Whether the value is made under a lambda. */
    public boolean isScoped() {
        return kind == EACH || kind == PRESENT;
    }
}
