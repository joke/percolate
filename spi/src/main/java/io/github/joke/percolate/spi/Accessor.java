package io.github.joke.percolate.spi;

import java.util.Optional;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;

import static io.github.joke.percolate.spi.Subjects.none;

/**
 * Base for a strategy that resolves one segment of a source path to a member of the parent type: a getter, a method, or
 * a field. The author supplies the member and its code, which reads from a parent that is present. percolate reads only
 * from a present parent, so an accessor contains no code for an absent one.
 */
public abstract class Accessor implements ExpansionStrategy {

    /** Resolve the one source-path {@code segment} to an accessor on {@code parent}, or empty when none matches. */
    @OverrideOnly
    protected abstract Optional<Step> accessor(TypeUse parent, String segment, ResolveCtx ctx);

    /**
     * The segment that {@code member} answers to, or empty. It only serves the text of an error about an unknown name.
     */
    @OverrideOnly
    protected Optional<String> segment(final Member member, final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public final Stream<String> properties(final TypeUse parent, final ResolveCtx ctx) {
        return ctx.members(parent).flatMap(member -> segment(member, ctx).stream());
    }

    @Override
    public final Stream<Read> reads(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return accessor(parent, segment, ctx)
                .map(step -> new Read(
                        step.getLabel(), step.getWeight(), step.getCodegen(), step.getType(), step.getSubject()))
                .stream();
    }

    /** One resolved member access: the produced type, debug label, weight, code, and where the member is declared. */
    @Value
    @AllArgsConstructor
    public static class Step {
        TypeUse type;
        String label;
        int weight;
        OperationCodegen codegen;

        @EqualsAndHashCode.Exclude
        Subject subject;

        public Step(final TypeUse type, final String label, final int weight, final OperationCodegen codegen) {
            this(type, label, weight, codegen, none());
        }

        /** This step with the declaration of the member. */
        public Step at(final Subject declaration) {
            return new Step(type, label, weight, codegen, declaration);
        }
    }
}
