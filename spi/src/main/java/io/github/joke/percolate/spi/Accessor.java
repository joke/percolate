package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.TypeUse.nullable;

/**
 * Base for a strategy that resolves one segment of a source path to a member of the parent type: a getter, a method, or
 * a field. The author supplies the member and its code. If the parent can be null, the base reads the member only from
 * a parent that is present, and the result can be null.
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
        return accessor(parent, segment, ctx).map(step -> readOf(step, parent, ctx)).stream();
    }

    @VisibleForTesting
    protected Read readOf(final Step step, final TypeUse parent, final ResolveCtx ctx) {
        final var result = step.getType();
        return parent.isNullable()
                ? new Read(
                        step.getLabel(),
                        step.getWeight(),
                        nullSafe(step.getCodegen(), parent.getType()),
                        nullableOutput(result, ctx),
                        step.getSubject())
                : new Read(step.getLabel(), step.getWeight(), step.getCodegen(), result, step.getSubject());
    }

    @VisibleForTesting
    protected TypeUse nullableOutput(final TypeUse output, final ResolveCtx ctx) {
        final var type = output.getType();
        return ctx.kind(type).isPrimitive() ? nullable(ctx.boxed(type)) : output.withNullness(NULLABLE);
    }

    /** The {@code access} over a parent that can be null: it gives null for an absent parent. */
    @VisibleForTesting
    protected OperationCodegen nullSafe(final OperationCodegen access, final TypeMirror parentType) {
        return inputs -> renderNullSafe(access, inputs.lambdaName(parentType), inputs);
    }

    @VisibleForTesting
    protected CodeBlock renderNullSafe(
            final OperationCodegen access, final String present, final IncomingValues inputs) {
        final var body = access.render(new SingleValue(CodeBlock.of("$N", present), inputs));
        return CodeBlock.of(
                "$T.ofNullable($L)$Z.map($N -> $L)$Z.orElse(null)", Optional.class, inputs.single(), present, body);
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
