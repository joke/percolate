package io.github.joke.percolate.spi;

import java.util.Optional;
import java.util.Set;
import javax.lang.model.type.TypeMirror;

/**
 * The produce shape of a {@link Demand}, handed to {@link ExpansionStrategy#expand}: a producer answers "what produces
 * this demanded target?". It carries the demanded type and {@link Nullability}; the declared-children name set at the
 * current target level (the goal spec an assembly strategy gates on); and the words for the target in an error. The
 * in-effect {@code @Map} {@link Directive} (its {@code defaultValue}/{@code constant}, travelling with the demand,
 * never stamped on a Value) is inherited from {@link Demand}. The output type is the demand; the strategy declares its
 * input ports.
 *
 * <p>It exposes <b>no</b> candidate snapshot of in-scope source Values, only the type and the nullness of its one
 * {@link #source()}: a producer declares "what produces this
 * target?" and the driver binds each {@link OperationSpec} port to an in-scope source (or a fresh intermediate, or
 * grounds a type-variable port by matching); a strategy that needs a source element type declares a type-variable port
 * instead of enumerating.
 */
public interface ProduceDemand extends Demand {

    /** The type the strategy is being asked to produce. */
    TypeMirror targetType();

    /** The nullness the strategy is being asked to produce — part of the demanded Value's identity. */
    Nullability targetNullness();

    /**
     * The one source that this demand can use: the value of the declared source path, or the implicit source of a return
     * value or of an element. Empty if the target has no source of its own, such as a constant, a target with a
     * {@code defaultValue} (its {@link Port#ARGUMENT argument} has the source), or a target that only has nested targets.
     */
    Optional<DeclaredSource> source();

    /**
     * The declared-children name set at the current target level (e.g. {@code {number, street}} for a target whose
     * dotted paths declare {@code number} and {@code street}). Assembly strategies gate on it; empty otherwise.
     */
    Set<String> declaredChildren();

    /**
     * The target in words, as an error names it: {@code the target 'name' in map(examples.User)}. A strategy uses it
     * in the text of a {@link Offer#refusal refusal}, or to limit an offer to a declared target. Empty if this demand is an intermediate value of a conversion,
     * because the author did not declare its type and its nullness.
     */
    Optional<String> declaredTarget();

    /**
     * The nullness of an element type of the demanded container, such as the {@code B} of {@code List<B>}. A strategy
     * reads it to declare the target element of an element mapping; it never reads an annotation itself. The answer
     * comes from the processor's one nullness rule, applied at the type that declares the mapper method.
     */
    Nullability elementNullness(TypeMirror elementType);
}
