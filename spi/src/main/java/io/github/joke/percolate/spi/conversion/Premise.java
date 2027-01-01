package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.Value;

import static io.github.joke.percolate.spi.conversion.Premise.Kind.BRANCH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.FROM;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.INPUT;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.NAMED;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.OTHERWISE;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.PRESENT;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.SOURCE;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.TEXT;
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
        /** The parameter of the mapper method that has a name. */
        INPUT,
        /** The declared member of the target. */
        MEMBER,
        /** A value that is made from a text that the author wrote, such as a default. */
        TEXT,
        /** The declared type, made from the source of the goal as one of its subtypes, thus in a body of its own. */
        BRANCH,
        /** The target of the goal for a source without a branch, thus in a body of its own. */
        OTHERWISE
    }

    Kind kind;

    /** The name under which the code of the rule reads the value. */
    String name;

    TypeUse type;

    /**
     * The type of the variable for {@code EACH}, {@code PRESENT} and {@code BRANCH}, or of the text for {@code TEXT}.
     */
    Optional<TypeUse> variable;

    /**
     * The name of the ambient value for {@code NAMED}, the text for {@code TEXT}, or for {@code OTHERWISE} the reason
     * why the author must declare the value.
     */
    String key;

    /** Whether the code of the rule makes the value only later, in a lambda of its own. */
    boolean inLambda;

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
        return each("element", element, target);
    }

    /**
     * {@link #each(TypeUse, TypeUse)} under the name {@code name}, for a step with more than one content, such as the
     * key and the value of a map. An error of the content says the name.
     */
    public static Premise each(final String name, final TypeUse element, final TypeUse target) {
        return new Premise(EACH, name, target, Optional.of(element), "", false);
    }

    public static Premise present(final TypeUse content, final TypeUse target) {
        return new Premise(PRESENT, "content", target, Optional.of(content), "", false);
    }

    public static Premise named(final String name, final TypeUse type, final String key) {
        return new Premise(NAMED, name, type, Optional.empty(), key, false);
    }

    /**
     * The parameter of the mapper method with the name {@code name}, as a value of the type {@code type}. Percolate
     * converts the parameter, if necessary. Only a goal that {@link Goal#hasNamedArguments()} can use a rule with this
     * premise.
     */
    public static Premise input(final String name, final TypeUse type) {
        return new Premise(INPUT, name, type, Optional.empty(), "", false);
    }

    public static Premise member(final String name, final TypeUse type) {
        return new Premise(MEMBER, name, type, Optional.empty(), "", false);
    }

    /** A value of the type {@code target} that is made from {@code text}, a text of the type {@code string}. */
    public static Premise text(final String name, final TypeUse string, final TypeUse target, final String text) {
        return new Premise(TEXT, name, target, Optional.of(string), text, false);
    }

    /**
     * A value of the type {@code target} that is made from the source of the goal as {@code subtype}, under the name
     * {@code name}. A rule with more than one branch gives each one a name of its own. The goal of this
     * premise has the nullness of the target of the rule, no declarations and only the ambient values.
     */
    public static Premise branch(final String name, final TypeUse subtype, final TypeUse target) {
        return new Premise(BRANCH, name, target, Optional.of(subtype), "", false);
    }

    /**
     * The target of the goal for a source without a branch: the goal itself without its branches. It needs a declaration
     * of the author, which is a source of the return value, or parts of the target. Without one, the engine refuses the
     * rule with the text {@code reason}.
     */
    public static Premise otherwise(final TypeUse target, final String reason) {
        return new Premise(OTHERWISE, "otherwise", target, Optional.empty(), reason, false);
    }

    /**
     * This premise for code that evaluates the value in a lambda. A method with a checked exception cannot give such a
     * value.
     */
    public Premise deferred() {
        return new Premise(kind, name, type, variable, key, true);
    }

    /** Whether the value is made in a body of its own, such as that of a lambda or of a branch. */
    public boolean isScoped() {
        return kind == EACH || kind == PRESENT || kind == BRANCH || kind == OTHERWISE;
    }
}
