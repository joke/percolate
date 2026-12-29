package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;

/**
 * How the values of one type are written as a text. A strategy author writes one class for each type. It gives the
 * literal of a text that a declaration names, such as a {@code constant}, and optionally the two conversions at runtime.
 * The three answers must agree: a text that is a literal of a type is the same value at runtime.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}. If more than one form matches a type, a
 * mapping that needs one is an error.
 */
public interface TextForm extends Extension {

    /** Whether this form describes the text of {@code type}. */
    boolean matches(TypeMirror type, ResolveCtx ctx);

    /**
     * The expression for the value that {@code text} stands for, of the type {@code type}. It is empty if the text is no
     * value of the type, and percolate then reports the text. A form that cannot check a text during the compilation
     * returns the code of {@link #fromText} for it.
     */
    Optional<CodeBlock> literal(String text, TypeMirror type, ResolveCtx ctx);

    /**
     * The text of {@code value}, which has the type {@code type} and is not {@code null}, or empty if a value of this
     * type does not become a text. The code never throws and declares no checked exception. Whether the answer is empty
     * must not depend on {@code value}: percolate asks one time to decide if it offers the conversion.
     */
    default Optional<CodeBlock> toText(final CodeBlock value, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.empty();
    }

    /**
     * The value of the type {@code type} that {@code text} stands for at runtime, or empty if a text does not become a
     * value of this type. {@code text} is a {@code String} that is not {@code null}. The code can throw for a wrong
     * text, so the conversion is partial, and it declares no checked exception. Whether the answer is empty must not
     * depend on {@code text}.
     */
    default Optional<CodeBlock> fromText(final CodeBlock text, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
