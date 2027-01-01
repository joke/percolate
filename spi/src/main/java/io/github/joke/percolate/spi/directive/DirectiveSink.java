package io.github.joke.percolate.spi.directive;

import io.github.joke.percolate.spi.Subject;
import java.util.List;
import java.util.Optional;

/**
 * What a {@link DirectiveReader} declares about one mapper method. Each method of this interface states one fact about
 * the structure of the mapping, and percolate does not know the annotation that the fact comes from.
 *
 * <p>{@link #bind} declares a target binding, optionally pinned to a source path; {@link #bindAll} declares that each
 * open property of a target gets the property of a source that has the same name, optionally with a second object below
 * that source; {@link #input} attaches an option, which is an author-declared configuration value, to a binding,
 * keyed by a name that percolate does not interpret; {@link #ignoreTarget} leaves a property to the default of its
 * class; {@link #ignoreSource} leaves out a property or a parameter of the source; {@link #using} names the method that
 * gives the value of a target; {@link #branch} declares a mapping of its own for a subtype of the source of the return
 * value;
 * {@link #unmapped} sets how unmapped properties of the method are reported; {@link #reverse} declares that the method
 * is the reverse of a different one; {@link #reject} states that what the author wrote is malformed on the reader's own
 * terms.
 *
 * <p>A rejection is <b>unconditional</b>: the declaration itself is wrong, so it is reported whether or not anything
 * asks for that path.
 *
 * <p>A reader does not declare the children of a target: percolate takes them from the bound target paths.
 *
 * <p>If only one kind of operation may read the declared source, a reader binds the target without a source and binds the
 * source to its child {@code Goal.ARGUMENT}. No other route to the target then has a source.
 */
public interface DirectiveSink extends LevelSink {

    /** Declares a target binding at {@code targetPath}, optionally pinned to {@code sourcePath} (empty for none). */
    void bind(List<String> targetPath, List<String> sourcePath, Subject subject);

    /**
     * Declares that each open property of the target at {@code targetPath} is bound to the property with the same name
     * of the object at {@code sourcePath}. An empty {@code sourcePath} is the implicit source of the method. A property
     * is open if it is asked for, and no other declaration names it or a part of it.
     *
     * <p>If {@code overPath} is not empty, the object at {@code sourcePath} is laid over the object at
     * {@code overPath}: a property that the first one does not have comes from the second one.
     */
    void bindAll(List<String> targetPath, List<String> sourcePath, List<String> overPath, Subject subject);

    /** Attaches the option {@code input} — scalar or structured — to the binding at {@code targetPath}. */
    void input(List<String> targetPath, DirectiveInput input);

    /**
     * Declares that only a call of a method with the name {@code method} gives the value of the binding at
     * {@code targetPath}. The inputs and the source of the binding apply to the argument of that method.
     * For a binding without a source, the arguments are the parameters of the mapper method with the names of the
     * parameters of the method.
     */
    void using(List<String> targetPath, String method, Subject subject);

    /**
     * Declares a branch of the return value: a source value of one subtype has a mapping of its own. {@code input}
     * names what the strategy of the reader needs. Percolate keeps the branches in the order of their declaration,
     * apart from the options, and does not interpret them.
     *
     * <p>In a reverse of the method, percolate uses {@link DirectiveInput#getReversal the statement} of {@code input}.
     * A replacement is a branch of the reverse method, after the branches that the reverse method declares. A branch
     * without a statement is a compile error there.
     */
    void branch(DirectiveInput input);

    /** Declares that the property at {@code targetPath} is not set, so the default of its class stays. */
    void ignoreTarget(List<String> targetPath, Subject subject);

    /**
     * Declares that the property or the parameter at {@code sourcePath} is left out on purpose, so it is not reported
     * as a value that nothing reads. The path starts with a parameter.
     */
    void ignoreSource(List<String> sourcePath, Subject subject);

    /**
     * Declares that the method is the reverse of the method {@code method} of the mapper, or without a name of the one
     * method whose types are the opposite ones. Percolate selects that method and derives the declarations from what the
     * readers declare about it, so a reader does not see it.
     */
    void reverse(Optional<String> method, Subject subject);
}
