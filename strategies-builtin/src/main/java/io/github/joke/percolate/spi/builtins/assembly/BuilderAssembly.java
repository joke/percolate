package io.github.joke.percolate.spi.builtins.assembly;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.IncomingValues;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.Labels;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Property.extra;
import static io.github.joke.percolate.spi.Shape.BUILDER;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.assembly.Setters.propertyOf;
import static java.util.Comparator.comparing;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.type.TypeKind.TYPEVAR;

/**
 * The shape every builder convention shares. It lives in {@code percolate-strategies-builtin}, <b>not</b> in
 * {@code percolate-spi}: a third party adds a convention by shipping its own
 * {@code @AutoService(ExpansionStrategy.class)} implementation, so the SPI gains no builder-named type.
 *
 * <p>A class has this form if the convention finds its builder, the builder has a {@code build()} method that gives the
 * class, and the names of its one-argument methods follow the convention. Each such method is one optional property. A
 * method that is no property of the class, see {@code ExtraMethods}, can be supplied, and nothing asks for it.
 *
 * <p>It emits <b>one</b> n-ary {@link Rule} with a {@link Premise#member} for each supplied property, never a chain of
 * per-setter operations: totality is enforced only by member premises on a single operation.
 *
 * <p>A subclass supplies only its convention: where the builder comes from ({@link #builderFor}), how the chain opens
 * ({@link #entryCall}), how that reads in a debug label ({@link #labelHead}), which property a method name gives
 * ({@link #property}), and whether the names follow the convention ({@link #follows}). Its {@link #rank} separates it
 * from the other conventions.
 */
public abstract class BuilderAssembly implements ExpansionStrategy {

    private static final String BUILD = "build";

    @Override
    public final Stream<Shape> shapes(final TypeUse target, final ResolveCtx ctx) {
        return ctx.asTypeElement(target.getType()).flatMap(element -> shapeOf(target.getType(), element, ctx)).stream();
    }

    /** The builder type this convention finds for {@code targetElement}, or empty when it does not apply. */
    @OverrideOnly
    protected abstract Optional<TypeElement> builderFor(TypeElement targetElement, ResolveCtx ctx);

    /** Renders the call that opens the chain — a static factory on the target, or a builder construction. */
    @OverrideOnly
    protected abstract CodeBlock entryCall(TypeElement targetElement, TypeElement builderElement);

    /** How the chain opener reads in a debug label, e.g. {@code Person.builder}. */
    @OverrideOnly
    protected abstract String labelHead(TypeElement targetElement, TypeElement builderElement);

    /** The property that the builder method {@code method} sets. By default the name of the method, as fluent builders use. */
    @OverrideOnly
    protected Optional<String> property(final String method) {
        return Optional.of(method);
    }

    /** Whether a builder whose one-argument methods have the names {@code methods} follows this convention. */
    @OverrideOnly
    protected abstract boolean follows(List<String> methods);

    /**
     * The place of this convention if a target offers more than one of them; the lowest one wins. Two conventions with
     * the same rank make such a target an error.
     */
    @OverrideOnly
    protected abstract int rank();

    /** The property that {@code method} sets if its name is {@code prefix} and then a name that starts upper case. */
    @VisibleForTesting
    protected Optional<String> prefixed(final String prefix, final String method) {
        return Setters.property(method, prefix);
    }

    @VisibleForTesting
    protected Optional<Shape> shapeOf(
            final TypeMirror targetType, final TypeElement targetElement, final ResolveCtx ctx) {
        return builderFor(targetElement, ctx)
                .filter(builder -> hasBuild(builder, targetType, ctx))
                .flatMap(builder -> shapeWith(targetElement, builder, setters(builder, ctx), ctx));
    }

    @VisibleForTesting
    protected Optional<Shape> shapeWith(
            final TypeElement targetElement,
            final TypeElement builder,
            final List<ExecutableElement> setters,
            final ResolveCtx ctx) {
        final var names = setters.stream()
                .map(setter -> setter.getSimpleName().toString())
                .collect(toUnmodifiableList());
        if (!follows(names)) {
            return Optional.empty();
        }
        final var byProperty = byProperty(setters);
        final var extras = ExtraMethods.of(targetElement, builder, byProperty.keySet(), ctx);
        final var properties = byProperty.entrySet().stream()
                .map(entry -> builderProperty(entry.getKey(), entry.getValue(), extras, ctx))
                .collect(toUnmodifiableList());
        return Optional.of(Shape.of(
                BUILDER + rank(), properties, supplied -> rule(targetElement, builder, byProperty, supplied, ctx)));
    }

    @VisibleForTesting
    protected Property builderProperty(
            final String name, final ExecutableElement setter, final Set<String> extras, final ResolveCtx ctx) {
        final var property = propertyOf(name, setter, ctx);
        return extras.contains(name) ? extra(name, property.getType()) : property;
    }

    // The builder's non-private, single-argument, self-returning methods. Lombok names its own helpers with a '$'.
    @VisibleForTesting
    protected List<ExecutableElement> setters(final TypeElement builder, final ResolveCtx ctx) {
        return ctx.membersOf(builder)
                .flatMap(member -> Setters.oneArgument(member, ctx))
                .filter(method -> method.getSimpleName().toString().indexOf('$') < 0)
                .filter(method -> returnsBuilder(method, builder, ctx))
                .collect(toUnmodifiableList());
    }

    // The methods by their property, the first one of a name.
    @VisibleForTesting
    protected Map<String, ExecutableElement> byProperty(final List<ExecutableElement> setters) {
        return setters.stream()
                .flatMap(setter ->
                        property(setter.getSimpleName().toString()).stream().map(name -> Map.entry(name, setter)))
                .collect(toMap(Map.Entry::getKey, Map.Entry::getValue, (first, second) -> first, LinkedHashMap::new));
    }

    // Whether builder carries a non-private, no-argument build() producing the wanted target.
    @VisibleForTesting
    protected boolean hasBuild(final TypeElement builder, final TypeMirror targetType, final ResolveCtx ctx) {
        return ctx.membersOf(builder)
                .flatMap(member -> noArgMethodNamed(member, BUILD, ctx).stream())
                .anyMatch(build -> ctx.isAssignable(ctx.erasure(build.getReturnType()), ctx.erasure(targetType)));
    }

    // A fluent setter returns the builder itself (erasure-compared, so a self-typed generic builder matches).
    @VisibleForTesting
    protected boolean returnsBuilder(final ExecutableElement method, final TypeElement builder, final ResolveCtx ctx) {
        return ctx.isAssignable(ctx.erasure(method.getReturnType()), ctx.erasure(builder.asType()))
                || returnsSelfType(method, builder, ctx);
    }

    // A base class of builders declares B extends Base<B> and returns B, which stands for the builder itself.
    @VisibleForTesting
    protected boolean returnsSelfType(final ExecutableElement method, final TypeElement builder, final ResolveCtx ctx) {
        final var returned = method.getReturnType();
        if (ctx.kind(returned) != TYPEVAR) {
            return false;
        }
        final var bound = ctx.erasure(returned);
        return ctx.isAssignable(ctx.erasure(builder.asType()), bound)
                && Optional.ofNullable(method.getEnclosingElement())
                        .filter(declaring -> ctx.isAssignable(bound, ctx.erasure(declaring.asType())))
                        .isPresent();
    }

    // member as a non-private, no-argument method named exactly name, else empty.
    @VisibleForTesting
    protected Optional<ExecutableElement> noArgMethodNamed(
            final Element member, final String name, final ResolveCtx ctx) {
        return Optional.of(member)
                .filter(ctx::isMethod)
                .filter(method -> !ctx.isPrivate(method))
                .flatMap(found -> Optional.of((ExecutableElement) found)
                        .filter(method -> method.getSimpleName().contentEquals(name))
                        .filter(method -> method.getParameters().isEmpty()));
    }

    // The target's static, non-private, no-argument factory named name — the shared half of every static-factory
    // convention (builder(), newBuilder()).
    @VisibleForTesting
    protected Optional<TypeElement> staticFactoryBuilder(
            final TypeElement targetElement, final String name, final ResolveCtx ctx) {
        // The factory of the target itself hides one of a superclass, which javac lists too.
        return ctx.membersOf(targetElement)
                .flatMap(member -> noArgMethodNamed(member, name, ctx).stream())
                .filter(ctx::isStatic)
                .min(comparing(factory -> !targetElement.equals(factory.getEnclosingElement())))
                .flatMap(entry -> ctx.asTypeElement(entry.getReturnType()))
                .filter(builder -> !ctx.isPrivate(builder));
    }

    // One member premise per supplied property, named after the property (not the method) and typed from the method's
    // parameter. The member premise is what forces the value to be produced.
    @VisibleForTesting
    protected Rule rule(
            final TypeElement targetElement,
            final TypeElement builderElement,
            final Map<String, ExecutableElement> byProperty,
            final List<String> supplied,
            final ResolveCtx ctx) {
        final var matched =
                supplied.stream().map(name -> setterOf(byProperty, name)).collect(toUnmodifiableList());
        final var premises = range(0, supplied.size())
                .mapToObj(index -> premise(supplied.get(index), matched.get(index), ctx))
                .collect(toUnmodifiableList());
        final var methods = matched.stream()
                .map(setter -> setter.getSimpleName().toString())
                .collect(toUnmodifiableList());
        return Rule.of(
                Rule.Kind.BUILD,
                label(targetElement, builderElement, premises),
                STEP,
                buildCodegen(targetElement, builderElement, methods, supplied),
                premises);
    }

    @VisibleForTesting
    protected ExecutableElement setterOf(final Map<String, ExecutableElement> byProperty, final String name) {
        return requireNonNull(byProperty.get(name));
    }

    @VisibleForTesting
    protected Premise premise(final String name, final ExecutableElement setter, final ResolveCtx ctx) {
        return Premise.member(name, propertyOf(name, setter, ctx).getType());
    }

    @VisibleForTesting
    protected String label(
            final TypeElement targetElement, final TypeElement builderElement, final List<Premise> premises) {
        final var params = premises.stream()
                .map(premise -> Labels.simple(premise.getType().getType()))
                .collect(joining(", "));
        return labelHead(targetElement, builderElement) + "(" + params + ").build()";
    }

    @VisibleForTesting
    protected OperationCodegen buildCodegen(
            final TypeElement targetElement,
            final TypeElement builderElement,
            final List<String> setterNames,
            final List<String> declared) {
        return inputs -> renderChain(targetElement, builderElement, setterNames, declared, inputs);
    }

    // The whole assembly as ONE expression. Every chain continuation carries a $Z wrap marker so a long generated
    // chain wraps at its call boundaries.
    @VisibleForTesting
    protected CodeBlock renderChain(
            final TypeElement targetElement,
            final TypeElement builderElement,
            final List<String> setterNames,
            final List<String> declared,
            final IncomingValues inputs) {
        final var chain = CodeBlock.builder().add(entryCall(targetElement, builderElement));
        for (var i = 0; i < setterNames.size(); i++) {
            chain.add("$Z.$N($L)", setterNames.get(i), inputs.byName(declared.get(i)));
        }
        return chain.add("$Z.$N()", BUILD).build();
    }
}
