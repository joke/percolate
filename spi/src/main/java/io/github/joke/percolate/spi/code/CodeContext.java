package io.github.joke.percolate.spi.code;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import javax.lang.model.SourceVersion;
import javax.lang.model.type.TypeMirror;

/**
 * What a {@link Codegen} can ask for. A premise is read by its name, so the order of the premises of a rule has no effect
 * on the code.
 *
 * <p>percolate renders a value or a body when the code asks for it, and keeps the result. A second question gives the
 * same text. The generated names follow the order in which the code asks.
 *
 * <p>A name that does not exist is an error that names the step and its premises.
 */
public interface CodeContext {

    /**
     * The only value of the step. It is an error if the rule does not have exactly one premise for a value. A value that
     * stands two times in the generated code is evaluated two times, unless it is a variable.
     */
    CodeBlock value();

    /** The value of the premise with the name {@code premise}. */
    CodeBlock value(String premise);

    /** The only body of the step. It is an error if the rule does not have exactly one premise with a body. */
    Body body();

    /** The body of the premise with the name {@code premise}. */
    Body body(String premise);

    /**
     * The body of the premise with the name {@code premise}, whose variable is read with {@code variable}, such as the
     * key of an entry. percolate gives it no name of its own. The first question for a body states how its variable is
     * read. A later one with a different expression, or one for a body without a variable, is an error.
     */
    Body body(String premise, CodeBlock variable);

    /**
     * The reference to the class member that the rule requests with a {@link MemberRequest} of this {@code dedupKey},
     * which is the name of the field or of the method.
     */
    CodeBlock member(String dedupKey);

    /**
     * A new name that starts with {@code hint}. No parameter, local variable or lambda parameter that is visible here has
     * it. Each call gives a different name.
     */
    String newName(String hint);

    /** A new name, as {@link #newName(String)}, for a variable that holds a value of {@code type}. */
    String newName(TypeMirror type);

    /**
     * The statement that declares the local variable {@code name} of the type {@code type} with {@code value}. It follows
     * the options for local variables. With {@code var}, {@code value} must have the type by itself.
     */
    CodeBlock local(TypeMirror type, String name, CodeBlock value);

    /** The {@link SourceVersion} for which the generated class is compiled. */
    SourceVersion sourceVersion();

    /**
     * This context with a different {@link #value()}. The values with a name and the bodies stay. See
     * {@link Codegen#after}.
     */
    CodeContext with(CodeBlock value);
}
