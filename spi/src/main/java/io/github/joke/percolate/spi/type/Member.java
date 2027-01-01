package io.github.joke.percolate.spi.type;

import io.github.joke.percolate.spi.ResolveCtx;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import lombok.Value;

import static io.github.joke.percolate.spi.type.Member.Kind.CONSTRUCTOR;
import static io.github.joke.percolate.spi.type.Member.Kind.FIELD;
import static io.github.joke.percolate.spi.type.Member.Kind.METHOD;
import static javax.lang.model.element.Modifier.STATIC;

/**
 * A constructor, method, field or enum constant of a type, as a member of one use of that type: the type variables are
 * replaced by the type arguments of the use, with their nullness. {@link ResolveCtx#members} gives it. A strategy
 * never reads a type of a member from the compiler, so it cannot forget the replacement.
 */
@Value
public class Member {

    /** What a member is. */
    public enum Kind {
        CONSTRUCTOR,
        METHOD,
        FIELD,
        ENUM_CONSTANT
    }

    Kind kind;

    String name;

    /** The result of a method, the type of a field, or the type that a constructor makes. */
    TypeUse type;

    /** The parameters of a method or a constructor, in their order. */
    List<Parameter> parameters;

    /**
     * The type variables that a method or a constructor declares itself, in their order. The variables of the class are
     * replaced in the types; these stay, and code that calls the method chooses them.
     */
    List<TypeUse> typeVariables;

    Set<Modifier> modifiers;

    /** Whether a supertype of the queried type declares it. */
    boolean inherited;

    /** The declaration, for the position of an error. Never read a type from it. */
    Element element;

    public boolean isConstructor() {
        return kind == CONSTRUCTOR;
    }

    public boolean isMethod() {
        return kind == METHOD;
    }

    public boolean isField() {
        return kind == FIELD;
    }

    public boolean isStatic() {
        return modifiers.contains(STATIC);
    }

    /** One parameter of a method or a constructor. */
    @Value
    public static class Parameter {
        String name;
        TypeUse type;
    }
}
