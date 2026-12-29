package io.github.joke.percolate.spi.builtins.assembly;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.spi.Construction;
import io.github.joke.percolate.spi.IncomingValues;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.Labels;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.CodeBlock.join;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Property.extra;
import static io.github.joke.percolate.spi.Shape.BUILDER;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.assembly.Setters.accepting;
import static io.github.joke.percolate.spi.builtins.assembly.Setters.propertyOf;
import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;

/**
 * The shape every builder convention shares. It lives in {@code percolate-strategies-builtin}, <b>not</b> in
 * {@code percolate-spi}: a third party adds a convention by shipping its own
 * {@code @AutoService(Extension.class)} implementation, so the SPI gains no builder-named type.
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
public abstract class BuilderAssembly implements Construction {

    private static final String BUILD = "build";

    @Override
    public final Stream<Shape> constructions(final TypeUse target, final ResolveCtx ctx) {
        return ctx.asTypeElement(target.getType()).flatMap(element -> shapeOf(target, element, ctx)).stream();
    }

    @Override
    public final Optional<String> unavailable(final TypeUse target, final ResolveCtx ctx) {
        return Optional.of("it has no builder");
    }

    /** The builder type this convention finds for {@code target}, or empty when it does not apply. */
    @OverrideOnly
    protected abstract Optional<TypeUse> builderFor(TypeUse target, TypeElement targetElement, ResolveCtx ctx);

    /** Renders the call that opens the chain — a static factory on the target, or a builder construction. */
    @OverrideOnly
    protected abstract CodeBlock entryCall(TypeUse target, TypeElement targetElement, TypeUse builder);

    /** How the chain opener reads in a debug label, e.g. {@code Person.builder}. */
    @OverrideOnly
    protected abstract String labelHead(TypeElement targetElement, TypeUse builder);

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
    protected Optional<Shape> shapeOf(final TypeUse target, final TypeElement targetElement, final ResolveCtx ctx) {
        return builderFor(target, targetElement, ctx)
                .filter(builder -> hasBuild(builder, target, ctx))
                .flatMap(builder -> shapeWith(target, targetElement, builder, setters(builder, ctx), ctx));
    }

    @VisibleForTesting
    protected Optional<Shape> shapeWith(
            final TypeUse target,
            final TypeElement targetElement,
            final TypeUse builder,
            final List<Member> setters,
            final ResolveCtx ctx) {
        final var names = setters.stream().map(Member::getName).collect(toUnmodifiableList());
        if (!follows(names)) {
            return Optional.empty();
        }
        final var byProperty = Setters.byProperty(setters.stream(), this::property);
        final var extras = ExtraMethods.of(target, builder, byProperty.keySet(), ctx);
        final var properties = byProperty.entrySet().stream()
                .map(entry -> builderProperty(entry.getKey(), entry.getValue(), extras))
                .collect(toUnmodifiableList());
        return Optional.of(Shape.of(
                BUILDER + rank(), properties, supplied -> rule(target, targetElement, builder, byProperty, supplied)));
    }

    @VisibleForTesting
    protected Property builderProperty(final String name, final List<Member> setters, final Set<String> extras) {
        final var property = propertyOf(name, setters);
        return extras.contains(name)
                ? extra(name, property.getType())
                        .overloaded(property.getOverloads())
                        .at(property.getSubject())
                : property;
    }

    // The builder's single-argument, self-returning methods. Lombok names its own helpers with a '$'.
    @VisibleForTesting
    protected List<Member> setters(final TypeUse builder, final ResolveCtx ctx) {
        return ctx.members(builder)
                .filter(Setters::takesOne)
                .filter(method -> method.getName().indexOf('$') < 0)
                .filter(method -> returns(method, builder, ctx))
                .collect(toUnmodifiableList());
    }

    // Whether builder carries a no-argument build() producing the wanted target.
    @VisibleForTesting
    protected boolean hasBuild(final TypeUse builder, final TypeUse target, final ResolveCtx ctx) {
        return noArgMethods(builder, BUILD, ctx).anyMatch(build -> returns(build, target, ctx));
    }

    // Whether the method gives the class of type, compared without type arguments.
    @VisibleForTesting
    protected boolean returns(final Member method, final TypeUse type, final ResolveCtx ctx) {
        return ctx.isAssignable(ctx.erasure(method.getType().getType()), ctx.erasure(type.getType()));
    }

    @VisibleForTesting
    protected Stream<Member> noArgMethods(final TypeUse type, final String name, final ResolveCtx ctx) {
        return ctx.members(type)
                .filter(member -> member.isMethod() && member.getParameters().isEmpty())
                .filter(member -> member.getName().equals(name));
    }

    // The builder of the target's static, no-argument factory named name, the shared half of every static-factory
    // convention (builder(), newBuilder()). The factory of the target itself hides one of a superclass.
    @VisibleForTesting
    protected Optional<TypeUse> staticFactoryBuilder(final TypeUse target, final String name, final ResolveCtx ctx) {
        return noArgMethods(target, name, ctx)
                .filter(Member::isStatic)
                .min(comparing(Member::isInherited))
                .flatMap(factory -> builderOf(factory, target, ctx));
    }

    // The type that the factory gives for the target: a type variable of the factory gets the type argument of the
    // target at its place, as Lombok declares them. A factory with a different number of type variables cannot be
    // called
    // for this target.
    @VisibleForTesting
    protected Optional<TypeUse> builderOf(final Member factory, final TypeUse target, final ResolveCtx ctx) {
        final var variables = factory.getTypeVariables();
        final var declared = factory.getType();
        if (variables.isEmpty() || target.getArguments().isEmpty()) {
            return Optional.of(declared);
        }
        return variables.size() == target.getArguments().size()
                ? ctx.asTypeElement(declared.getType())
                        .map(element -> substituted(element, declared, variables, target, ctx))
                : Optional.empty();
    }

    @VisibleForTesting
    protected TypeUse substituted(
            final TypeElement builder,
            final TypeUse declared,
            final List<TypeMirror> variables,
            final TypeUse target,
            final ResolveCtx ctx) {
        final var arguments = declared.getArguments().stream()
                .map(argument -> argumentOf(argument, variables, target, ctx))
                .collect(toUnmodifiableList());
        final var mirrors = arguments.stream().map(TypeUse::getType).toArray(TypeMirror[]::new);
        return new TypeUse(ctx.declaredType(builder, mirrors), NON_NULL, arguments);
    }

    @VisibleForTesting
    protected TypeUse argumentOf(
            final TypeUse argument, final List<TypeMirror> variables, final TypeUse target, final ResolveCtx ctx) {
        return range(0, variables.size())
                .filter(index -> ctx.isSameType(variables.get(index), argument.getType()))
                .mapToObj(target::argument)
                .findFirst()
                .orElse(argument);
    }

    // One member premise per supplied property, named after the property (not the method). The member premise is what
    // forces the value to be produced.
    @VisibleForTesting
    protected Rule rule(
            final TypeUse target,
            final TypeElement targetElement,
            final TypeUse builder,
            final Map<String, List<Member>> byProperty,
            final List<Property> supplied) {
        final var premises = supplied.stream()
                .map(property -> Premise.member(property.getName(), property.getType()))
                .collect(toUnmodifiableList());
        final var methods = supplied.stream()
                .map(property -> accepting(byProperty, property).getName())
                .collect(toUnmodifiableList());
        final var names = supplied.stream().map(Property::getName).collect(toUnmodifiableList());
        return Rule.of(
                Rule.Kind.BUILD,
                label(targetElement, builder, premises),
                STEP,
                buildCodegen(target, targetElement, builder, methods, names),
                premises);
    }

    @VisibleForTesting
    protected String label(final TypeElement targetElement, final TypeUse builder, final List<Premise> premises) {
        final var params = premises.stream()
                .map(premise -> Labels.simple(premise.getType().getType()))
                .collect(joining(", "));
        return labelHead(targetElement, builder) + "(" + params + ").build()";
    }

    @VisibleForTesting
    protected OperationCodegen buildCodegen(
            final TypeUse target,
            final TypeElement targetElement,
            final TypeUse builder,
            final List<String> setterNames,
            final List<String> declared) {
        return inputs -> renderChain(target, targetElement, builder, setterNames, declared, inputs);
    }

    // The whole assembly as ONE expression. Every chain continuation carries a $Z wrap marker so a long generated
    // chain wraps at its call boundaries.
    @VisibleForTesting
    protected CodeBlock renderChain(
            final TypeUse target,
            final TypeElement targetElement,
            final TypeUse builder,
            final List<String> setterNames,
            final List<String> declared,
            final IncomingValues inputs) {
        final var chain = CodeBlock.builder().add(entryCall(target, targetElement, builder));
        for (var i = 0; i < setterNames.size(); i++) {
            chain.add("$Z.$N($L)", setterNames.get(i), inputs.byName(declared.get(i)));
        }
        return chain.add("$Z.$N()", BUILD).build();
    }

    // The static factory of the target. A generic target states its type arguments, which javac cannot infer for the
    // start of a chain.
    @VisibleForTesting
    protected CodeBlock factoryCall(final TypeUse target, final TypeElement targetElement, final String name) {
        if (target.getArguments().isEmpty()) {
            return CodeBlock.of("$T.$N()", ClassName.get(targetElement), name);
        }
        final var witness = target.getArguments().stream()
                .map(argument -> CodeBlock.of("$T", TypeName.get(argument.getType())))
                .collect(toUnmodifiableList());
        return CodeBlock.of("$T.<$L>$N()", ClassName.get(targetElement), join(witness, ", "), name);
    }
}
