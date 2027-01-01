package io.github.joke.percolate.spi.code;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.TextForm;

import static io.github.joke.percolate.spi.code.Codegen.Form.EXPRESSION;
import static io.github.joke.percolate.spi.code.Codegen.Form.INFERRED;
import static io.github.joke.percolate.spi.code.Codegen.Form.STATEMENTS;

/**
 * The code of an extension for generated code: of a {@link Rule}, of a {@link Read}, of an operation of a container and
 * of a direction of a {@link TextForm}. The code asks the {@link CodeContext} for what it needs, such as the value of a
 * premise or the body of a lambda.
 *
 * <p>Code states its {@link #form()}. A code that states none is an expression that has the target type at each place.
 *
 * <p>When the code chains a call onto a value, prefix the leading {@code .} of the call with JavaPoet's {@code $Z}
 * (zero-width space) wrap mark, such as {@code "$L$Z.trim()"}. Below the column limit of JavaPoet the mark changes
 * nothing. Above it, a long chain wraps at a call and does not overflow one line.
 */
@FunctionalInterface
public interface Codegen {

    /** The generated code, in the form that {@link #form()} states. */
    CodeBlock render(CodeContext code);

    /** What the result of {@link #render} is. */
    default Form form() {
        return EXPRESSION;
    }

    /**
     * This code with the result of {@code first} as its {@link CodeContext#value()}, such as the end of a sequence for
     * its mapped elements. The result has the form of this code. The premises stay available to both.
     */
    default Codegen after(final Codegen first) {
        return new FormedCodegen(form(), code -> render(code.with(first.render(code))));
    }

    /**
     * {@code code} as an expression whose type the compiler finds only from its place, such as
     * {@code new ArrayList<>(…)}. Where the place gives no type, percolate adds a cast to the declared type. percolate
     * reads the form of the code of a rule. A code that puts such a code inside of its own expression, such as inside of
     * its own lambda, keeps the statement with its own form or with its own cast.
     */
    static Codegen inferred(final Codegen code) {
        return new FormedCodegen(INFERRED, code);
    }

    /**
     * {@code code} as the statements of a complete method body that returns the value. Where an expression is necessary,
     * percolate puts the statements into a helper method and calls it.
     */
    static Codegen statements(final Codegen code) {
        return new FormedCodegen(STATEMENTS, code);
    }

    /** What the result of a {@link Codegen} is. */
    enum Form {
        /** An expression that has the target type at each place. */
        EXPRESSION,
        /** An expression whose type the compiler finds only from its place. */
        INFERRED,
        /** The statements of a complete method body that returns the value. */
        STATEMENTS
    }
}
