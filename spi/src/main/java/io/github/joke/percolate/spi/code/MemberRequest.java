package io.github.joke.percolate.spi.code;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.TypeName;
import java.util.List;
import lombok.EqualsAndHashCode;
import lombok.Value;

/**
 * A strategy's request for a member of the generated mapper class, in one of two shapes: a {@link Field} initialized
 * once, or a {@link Method} with a statement body. Two requests with an equal {@code dedupKey} share one member. The
 * {@link Codegen} of the requesting rule gets the reference to the member with {@link CodeContext#member(String)} and
 * the same {@code dedupKey}.
 *
 * <p>With a {@link Method} request, a strategy puts a <b>statement sequence</b> into the member, and its rule still
 * renders one expression: a call to it.
 *
 * <p>A strategy that needs a value that is not shared, such as a {@code SimpleDateFormat} for each call, which is not
 * thread-safe, declares no member request and renders the value inline.
 *
 * <p>Construct only via {@link #field(TypeName, CodeBlock, String)} and
 * {@link #method(String, TypeName, List, CodeBlock, String)}.
 */
// Intentional pseudo-sealed base, mirroring Answer's Java 11 closed-hierarchy convention: a
// package-private constructor pins membership to the two leaves below, walked structurally by the generate
// stage rather than through a dispatch method.
public abstract class MemberRequest {

    /** Package-private to keep the shape pseudo-sealed: only the leaves below participate. */
    MemberRequest() {}

    /** A field member of {@code fieldType}, initialized once with {@code initializer}. */
    public static MemberRequest field(final TypeName fieldType, final CodeBlock initializer, final String dedupKey) {
        return new Field(fieldType, initializer, dedupKey);
    }

    /**
     * A method member returning {@code returnType} over {@code parameters}, with {@code body} as its complete
     * statement body. Percolate makes the name of the method from
     * {@code nameHint}, and gives it a different one if the hint is already in use.
     */
    public static MemberRequest method(
            final String nameHint,
            final TypeName returnType,
            final List<Parameter> parameters,
            final CodeBlock body,
            final String dedupKey) {
        return new Method(nameHint, returnType, parameters, body, dedupKey);
    }

    /** The content key this request deduplicates by across every method body of the generated type. */
    public abstract String getDedupKey();

    /** One parameter of a {@link Method} request: its type and the name its body refers to it by. */
    @Value
    public static class Parameter {
        TypeName type;
        String name;
    }

    /** A field leaf: emitted once with the requested type and initializer. */
    @Value
    @EqualsAndHashCode(callSuper = false)
    public static final class Field extends MemberRequest {
        TypeName fieldType;
        CodeBlock initializer;
        String dedupKey;
    }

    /** A method leaf: emitted once with the requested return type, parameters and body. */
    @Value
    @EqualsAndHashCode(callSuper = false)
    public static final class Method extends MemberRequest {
        String nameHint;
        TypeName returnType;
        List<Parameter> parameters;
        CodeBlock body;
        String dedupKey;

        Method(
                final String nameHint,
                final TypeName returnType,
                final List<Parameter> parameters,
                final CodeBlock body,
                final String dedupKey) {
            super();
            this.nameHint = nameHint;
            this.returnType = returnType;
            this.parameters = List.copyOf(parameters);
            this.body = body;
            this.dedupKey = dedupKey;
        }
    }
}
