package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.ChildScopeSpec.lifted;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.OperationSpec.mapping;
import static io.github.joke.percolate.spi.PortType.variable;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;
import static io.github.joke.percolate.spi.Widening.hidesElements;
import static io.github.joke.percolate.spi.Widening.weight;

/**
 * The single base a developer extends to declare a container in <b>one</b> class (design D5/D8). The author supplies a
 * type predicate ({@link #matches}), an element extractor ({@link #element}), this kind's declared erasure
 * ({@link #kindErasure}), its <b>element-sequence intermediate</b> erasure ({@link #intermediateErasure} — JDK
 * containers declare {@code java.util.stream.Stream}; a reactive container declares {@code Flux}), and the optional
 * kind-local operation snippets it supports — {@link #iterate}, {@link #collect}, {@link #wrap}, {@link #unwrap}, and
 * the same-kind scope-owning {@link #mapPresence}. The base is fully <b>target-driven</b>: every operation it emits is
 * keyed on the demanded target alone (no candidate is read), and it names no other container kind.
 *
 * <p><b>Kind is emergent from which operations are present.</b> A container that supplies {@link #collect} is a
 * sequence (List, Set, array, Flux); one that omits {@code collect} (supplying {@code wrap}/{@code unwrap}/
 * {@code mapPresence}) is a presence wrapper (Optional, Mono). There is no {@code SequenceContainer} /
 * {@code WrapperContainer} type distinction — the optional-operation set <em>is</em> the capability flag.
 *
 * <p>The per-element transform over the intermediate is <em>not</em> here: it is the generic stream {@code map}/
 * {@code flatMap} strategy ({@code StreamMap}), which composes with these over the declared intermediate. The same-kind
 * {@link #mapPresence} that a wrapper supplies is emitted here as a <b>functor lift</b> ({@code F<B> ← F<A>}, child
 * {@code A → B}) over a type-variable port grounded by the engine. The developer writes no graph or operation logic;
 * register with {@code @AutoService({ExpansionStrategy.class, SourceProjection.class})} like any other strategy.
 *
 * <p>A container is also the source-facing half of element mapping: it implements {@link SourceProjection} to project
 * a source of <b>its own kind</b> to its intermediate ({@code Cont<X> → Intermediate<X>}), so the engine can ground a
 * generic intermediate-map port against a cross-kind source without naming any kind. Only a container that can be
 * opened (supplies {@link #iterate}) projects; it projects only its own kind, so cross-paradigm bridges are never
 * invented.
 */
public abstract class Container implements ExpansionStrategy, SourceProjection {

    private static final String ELEMENT_ROLE = "element";
    private static final String SOURCE_ROLE = "source";
    private static final String STREAM_ROLE = "stream";

    /**
     * A unary, inline container snippet ({@code iterate}/{@code collect}/{@code wrap}).
     *
     * <p>When the rendered {@code CodeBlock} <b>chains a call onto its operand</b> (its format string appends
     * {@code .methodName(...)} after the spliced-in operand, e.g. {@code "$L$Z.stream()"}), prefix that call's leading
     * {@code .} with JavaPoet's {@code $Z} (zero-width space) wrap marker. This costs nothing below JavaPoet's column
     * limit — the rendered text is unchanged — but lets a long fluent pipeline built from several containers' snippets
     * wrap at a call boundary instead of rendering as one unbroken line. A snippet that prepends rather than chains
     * (e.g. {@code wrap}'s {@code "$T.of($L)"}) has no such call to mark.
     */
    @FunctionalInterface
    public interface UnarySnippet {
        /** Render the snippet over its single operand (the container, stream, or scalar expression). */
        CodeBlock render(CodeBlock operand);
    }

    /** Whether {@code type} is this container's kind. */
    @OverrideOnly
    protected abstract boolean matches(TypeMirror type, ResolveCtx ctx);

    /** The element of a {@code type} of this container's kind, with its nullness. */
    @OverrideOnly
    protected abstract TypeUse element(TypeUse type, ResolveCtx ctx);

    /** This kind's declared erasure ({@code List}/{@code Set}/{@code Optional}/{@code Flux}…); empty for arrays. */
    @OverrideOnly
    protected abstract Optional<TypeElement> kindErasure(ResolveCtx ctx);

    /** This container's element-sequence intermediate erasure (JDK = {@code java.util.stream.Stream}). */
    @OverrideOnly
    protected abstract TypeElement intermediateErasure(ResolveCtx ctx);

    /** Build this container's kind over {@code element}, or empty when not formable (e.g. a primitive element). */
    @OverrideOnly
    protected Optional<TypeUse> containerOf(final TypeUse element, final ResolveCtx ctx) {
        if (!ctx.isReferenceType(element.getType())) {
            return Optional.empty();
        }
        return kindErasure(ctx).map(erasure -> nonNull(ctx.declaredType(erasure, element.getType()), element));
    }

    /** Open an element stream over this container ({@code Cont<E> → Intermediate<E>}); empty when not supported. */
    public Optional<UnarySnippet> iterate() {
        return Optional.empty();
    }

    /**
     * Close the intermediate into a {@code target} of this container's kind ({@code Intermediate<E> → Cont<E>}, a
     * sequence); empty for a wrapper. Most kinds ignore the {@code target}; an array needs its component type.
     */
    public Optional<UnarySnippet> collect(final TypeUse target, final ResolveCtx ctx) {
        return Optional.empty();
    }

    /** Lift a single scalar into this container ({@code E → Cont<E>}); empty when there is no synchronous form. */
    public Optional<UnarySnippet> wrap() {
        return Optional.empty();
    }

    /**
     * The nullness {@link #wrap}'s scalar element port declares — {@code NON_NULL} by default, since most kinds'
     * wrap ({@code List.of}, {@code Set.of}, {@code Mono.just}, {@code Flux.just}) reject a {@code null} element.
     * Override to {@code NULLABLE} for a kind whose wrap is itself null-safe (e.g. {@code Optional.ofNullable}), so a
     * {@code @Nullable}-declared source binds directly.
     */
    @OverrideOnly
    protected Nullability wrapNullness() {
        return NON_NULL;
    }

    /**
     * Collapse this container to a scalar ({@code Cont<E> → E}); empty for a sequence. The snippet is total: it gives
     * {@code null} for an empty container, and it never throws.
     */
    public Optional<UnarySnippet> unwrap() {
        return Optional.empty();
    }

    /** The same-kind presence-preserving element map ({@code Cont<A> → Cont<B>}, scope-owning); empty otherwise. */
    public Optional<ScopeCodegen> mapPresence() {
        return Optional.empty();
    }

    /**
     * Target-driven emission (design D1): keyed only on the demanded target. When the target is this kind it offers
     * {@code collect}/{@code wrap}/{@code map}; when the target is this container's intermediate it offers
     * {@code iterate} (from its own kind); for any scalar target that accepts null a wrapper offers {@code unwrap}. The driver
     * sources each port and prunes the unreachable ones — no candidate is read.
     */
    @Override
    public final Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var to = demand.target().withNullness(NON_NULL);
        final var specs = Stream.<OperationSpec>builder();
        if (isProducible(to, ctx)) {
            produceMyKind(demand, to, ctx, specs);
        }
        if (isIntermediate(to.getType(), ctx)) {
            iterateInto(to, ctx, specs);
        }
        unwrapInto(demand.target(), ctx, specs);
        return specs.build().map(Offer::of);
    }

    /**
     * Projects an in-scope {@code source} of this container's kind, or of a subtype, to its intermediate ({@code Cont<X> →
     * Intermediate<X>}) for grounding-by-match only (design D8) — empty for any other source, and empty for a kind that
     * cannot be opened (no {@link #iterate}). The engine widens its match set with this so a generic intermediate-map
     * port grounds; the concrete intermediate is then produced by this container's own {@code iterate}.
     */
    @Override
    public final Stream<TypeUse> project(final TypeUse source, final ResolveCtx ctx) {
        if (iterate().isEmpty()) {
            return Stream.empty();
        }
        return asMyKind(source, ctx)
                .filter(this::hasElement)
                .flatMap(container -> intermediateOf(element(container, ctx), ctx))
                .stream();
    }

    @VisibleForTesting
    protected boolean isProducible(final TypeUse target, final ResolveCtx ctx) {
        return matches(target.getType(), ctx) && hasElement(target);
    }

    /** A raw type says nothing about its element, so there is nothing to map. */
    @VisibleForTesting
    protected boolean hasElement(final TypeUse container) {
        return !container.getArguments().isEmpty();
    }

    /** {@code source} as a type of this container's kind: a class that implements {@code List<A>} is a {@code List<A>}. */
    @VisibleForTesting
    protected Optional<TypeUse> asMyKind(final TypeUse source, final ResolveCtx ctx) {
        return matches(source.getType(), ctx)
                ? Optional.of(source)
                : kindErasure(ctx).flatMap(kind -> ctx.asSuper(source, kind));
    }

    @VisibleForTesting
    protected void produceMyKind(
            final ProduceDemand demand,
            final TypeUse to,
            final ResolveCtx ctx,
            final Stream.Builder<OperationSpec> specs) {
        final var elementOut = element(to, ctx);
        collect(to, ctx).ifPresent(close -> intermediateOf(elementOut, ctx)
                .ifPresent(intermediate -> specs.add(OperationSpec.of(
                        "collect", unary(close), CONTAINER, List.of(new Port(STREAM_ROLE, intermediate)), to))));
        wrap().filter(lift -> !hidesElements(demand, elementOut, ctx))
                .ifPresent(lift -> specs.add(OperationSpec.of(
                        "wrap",
                        unary(lift),
                        CONTAINER + weight(demand, elementOut, ctx),
                        List.of(new Port(ELEMENT_ROLE, elementOut.withNullness(wrapNullness()))),
                        to)));
        mapPresence().ifPresent(map -> kindErasure(ctx)
                .ifPresent(erasure -> addPresenceMap(map, erasure, elementOut, to, specs)));
    }

    // The same-kind presence-preserving map as a functor lift: a type-variable source port over this kind, and a
    // child scope lifting the element from the port's variable to the demanded element type.
    @VisibleForTesting
    protected void addPresenceMap(
            final ScopeCodegen map,
            final TypeElement erasure,
            final TypeUse elementOut,
            final TypeUse to,
            final Stream.Builder<OperationSpec> specs) {
        final var template = PortType.app(erasure, List.of(variable(0)));
        final var port = new Port(SOURCE_ROLE, nonNull(erasure.asType()), template);
        final var child = lifted(variable(0), elementOut.withNullness(wrapNullness()));
        specs.add(mapping("map", map, CONTAINER, List.of(port), to, child));
    }

    @VisibleForTesting
    protected void iterateInto(final TypeUse to, final ResolveCtx ctx, final Stream.Builder<OperationSpec> specs) {
        iterate().ifPresent(open -> containerOf(intermediateElement(to), ctx)
                .ifPresent(source -> specs.add(OperationSpec.of(
                        "iterate", unary(open), CONTAINER, List.of(new Port(SOURCE_ROLE, source)), to))));
    }

    @VisibleForTesting
    protected void unwrapInto(final TypeUse to, final ResolveCtx ctx, final Stream.Builder<OperationSpec> specs) {
        // unwrap is a consuming operation whose source (the wrapper) is structurally larger than its output: its port
        // is therefore reuse-only (Port.reuse) — the driver binds an in-scope Cont<to> source or the op does not apply,
        // never minting one. That is what keeps it bounded (you never wrap a value just to unwrap it).
        //
        // Its result can be null, so it is no offer for a NON_NULL demand. It weighs more than a mapping of the
        // wrapper, so a conversion runs only for a value that is present.
        if (!to.isNullable()) {
            return;
        }
        unwrap().ifPresent(collapse -> containerOf(to.withNullness(NON_NULL), ctx)
                .ifPresent(source -> specs.add(OperationSpec.of(
                        "unwrap",
                        unary(collapse),
                        CONTAINER + 2 * TIE_BREAK,
                        List.of(Port.byTypeOrDecline(SOURCE_ROLE, source)),
                        to))));
    }

    // ---- intermediate derivation (from the author-declared intermediateErasure; names no kind) ----------------

    @VisibleForTesting
    protected boolean isIntermediate(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isDeclared(type)
                && ctx.isSameType(
                        ctx.erasure(type), ctx.erasure(intermediateErasure(ctx).asType()));
    }

    @VisibleForTesting
    protected TypeUse intermediateElement(final TypeUse intermediate) {
        return intermediate.argument(0);
    }

    @VisibleForTesting
    protected Optional<TypeUse> intermediateOf(final TypeUse element, final ResolveCtx ctx) {
        if (!ctx.isReferenceType(element.getType())) {
            return Optional.empty();
        }
        return Optional.of(nonNull(ctx.declaredType(intermediateErasure(ctx), element.getType()), element));
    }

    @VisibleForTesting
    protected OperationCodegen unary(final UnarySnippet snippet) {
        return inputs -> snippet.render(inputs.single());
    }
}
