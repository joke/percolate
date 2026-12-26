package io.github.joke.percolate.spi;

import java.util.List;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import lombok.Value;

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

    Set<Modifier> modifiers;

    /** Whether a supertype of the queried type declares it. */
    boolean inherited;

    /** The declaration, for the position of an error. Never read a type from it. */
    Element element;

    public boolean isConstructor() {
        return kind == Kind.CONSTRUCTOR;
    }

    public boolean isMethod() {
        return kind == Kind.METHOD;
    }

    public boolean isField() {
        return kind == Kind.FIELD;
    }

    public boolean isStatic() {
        return modifiers.contains(Modifier.STATIC);
    }

    /** One parameter of a method or a constructor. */
    @Value
    public static class Parameter {
        String name;
        TypeUse type;
    }
}
