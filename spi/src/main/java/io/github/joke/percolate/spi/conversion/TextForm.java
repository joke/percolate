package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;

/**
 * How the values of one type are written as a text. An author writes one class for each type. It gives the
 * literal of a text that a declaration names, such as a {@code constant}, and optionally the two conversions at runtime.
 * The three answers must agree: a text that is a literal of a type is the same value at runtime.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}. If more than one form matches a type, a
 * mapping that needs one is an error.
 */
public interface TextForm extends Extension {

    /** Whether this form describes the text of {@code type}. */
    boolean matches(TypeUse type, ResolveCtx ctx);

    /**
     * The expression for the value that {@code text} stands for, of the type {@code type}. It is empty if the text is no
     * value of the type, and percolate then reports the text. A form that cannot check a text during the compilation
     * returns the expression of its conversion at runtime for it.
     */
    Optional<CodeBlock> literal(String text, TypeUse type, ResolveCtx ctx);

    /**
     * The code that gives the text of its value, which has the type {@code type} and is not {@code null}, or empty if a
     * value of this type does not become a text. The code never throws and declares no checked exception.
     */
    default Optional<Codegen> toText(final TypeUse type, final ResolveCtx ctx) {
        return Optional.empty();
    }

    /**
     * The code that gives the value of the type {@code type} that its value, a {@code String} that is not {@code null},
     * stands for at runtime, or empty if a text does not become a value of this type. The code can throw for a wrong
     * text, so the conversion is partial, and it declares no checked exception.
     */
    default Optional<Codegen> fromText(final TypeUse type, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
