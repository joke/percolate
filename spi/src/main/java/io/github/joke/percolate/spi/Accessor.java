package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.Value;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.TypeUse.nullable;

/**
 * Convenience base for the recurring <b>source-accessor</b> shape (design D6, source-path resolution): a strategy that
 * resolves one {@code @Map} source-path segment to a member read on the parent type — a getter, a fluent method, or a
 * visible field. Accessors answer the <b>descend</b> question: the driver hands a {@link DescendDemand} carrying the
 * concrete parent type ({@link DescendDemand#parent()}) and the single {@link DescendDemand#segment()} to resolve.
 * The base resolves the parent {@link TypeElement} (declining a non-declared parent), wires the one-port accessor
 * {@link OperationSpec} (a {@code value} port of the parent), and reads the produced
 * type at its member — so the author supplies only {@link #accessor}: the member match and its
 * rendering. If the parent is {@code NULLABLE}, the base reads the member only from a parent that is present, and the
 * result is {@code NULLABLE}: {@code Optional.ofNullable(parent).map(p -> p.member()).orElse(null)}. The produced output type is the strategy's answer, discovered from the member. It reads no candidate.
 */
public abstract class Accessor implements ExpansionStrategy {

    private static final String VALUE_ROLE = "value";

    /** Resolve the one source-path {@code segment} to an accessor on {@code parent}, or empty when none matches. */
    @OverrideOnly
    protected abstract Optional<Step> accessor(TypeElement parent, String segment, ResolveCtx ctx);

    @Override
    public final Stream<Offer> descend(final DescendDemand demand, final ResolveCtx ctx) {
        return ctx
                .asTypeElement(demand.parent().getType())
                .flatMap(parent -> accessor(parent, demand.segment(), ctx))
                .map(step -> toSpec(step, demand, ctx))
                .map(Offer::of)
                .stream();
    }

    @VisibleForTesting
    protected OperationSpec toSpec(final Step step, final DescendDemand demand, final ResolveCtx ctx) {
        final var parent = demand.parent();
        final var output = ctx.typeUse(step.getOutputType(), step.getMember());
        if (parent.isNullable()) {
            return OperationSpec.of(
                    step.getLabel(),
                    nullSafe(step.getCodegen(), parent.getType()),
                    step.getWeight(),
                    List.of(new Port(VALUE_ROLE, parent)),
                    nullableOutput(output, ctx));
        }
        return OperationSpec.of(
                step.getLabel(), step.getCodegen(), step.getWeight(), List.of(new Port(VALUE_ROLE, parent)), output);
    }

    /** The {@code output} of a parent that can be null. A primitive type becomes its wrapper. */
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

    /** One resolved member access: the produced type and the member that declares it, debug label, weight, code. */
    @Value
    public static class Step {
        TypeMirror outputType;
        Element member;
        String label;
        int weight;
        OperationCodegen codegen;
    }
}
