package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Shape.CONSTRUCTOR;
import static io.github.joke.percolate.spi.Shape.refused;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.element.ElementKind.CLASS;
import static javax.lang.model.element.Modifier.ABSTRACT;

// The two forms with a constructor that has parameters: the canonical constructor of a record, and the only accessible
// constructor of a class, with setters for the other properties. A class with more than one constructor and none
// without
// parameters cannot be built, because no rule selects one of them without the declarations.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class ConstructorCall implements ExpansionStrategy {

    // ElementKind.RECORD does not exist in the Java 11 API of this module.
    private static final String RECORD_KIND = "RECORD";

    @Override
    public Stream<Shape> shapes(final TypeUse target, final ResolveCtx ctx) {
        return ctx.asTypeElement(target.getType()).flatMap(element -> shapeOf(target, element, ctx)).stream();
    }

    @VisibleForTesting
    Optional<Shape> shapeOf(final TypeUse target, final TypeElement element, final ResolveCtx ctx) {
        if (isRecord(element)) {
            return canonical(element, ctx)
                    .map(constructor -> shape(Shape.RECORD, target, element, constructor, Map.of(), ctx));
        }
        return isInstantiable(element)
                ? classShape(target, element, constructors(element, ctx), ctx)
                : Optional.empty();
    }

    @VisibleForTesting
    boolean isRecord(final TypeElement element) {
        return RECORD_KIND.equals(element.getKind().name());
    }

    @VisibleForTesting
    boolean isInstantiable(final TypeElement element) {
        return element.getKind() == CLASS && !element.getModifiers().contains(ABSTRACT);
    }

    // A class with a constructor without parameters has the form of a bean instead.
    @VisibleForTesting
    Optional<Shape> classShape(
            final TypeUse target,
            final TypeElement element,
            final List<ExecutableElement> constructors,
            final ResolveCtx ctx) {
        if (constructors.stream()
                .anyMatch(constructor -> constructor.getParameters().isEmpty())) {
            return Optional.empty();
        }
        if (constructors.stream().skip(1).findAny().isPresent()) {
            return Optional.of(refused(CONSTRUCTOR, tooMany(element, constructors)));
        }
        return constructors.stream()
                .findFirst()
                .map(constructor -> shape(CONSTRUCTOR, target, element, constructor, Setters.of(element, ctx), ctx));
    }

    @VisibleForTesting
    List<ExecutableElement> constructors(final TypeElement element, final ResolveCtx ctx) {
        return ctx.membersOf(element)
                .filter(ctx::isConstructor)
                .flatMap(member ->
                        Stream.of((ExecutableElement) member).filter(constructor -> !ctx.isPrivate(constructor)))
                .collect(toUnmodifiableList());
    }

    // The constructor whose parameters have the types of the components, in their order. The components are the
    // instance fields of the record.
    @VisibleForTesting
    Optional<ExecutableElement> canonical(final TypeElement element, final ResolveCtx ctx) {
        final var components = ctx.membersOf(element)
                .filter(member -> ctx.isField(member) && !ctx.isStatic(member))
                .map(member -> ((VariableElement) member).asType())
                .collect(toUnmodifiableList());
        return ctx.membersOf(element)
                .filter(ctx::isConstructor)
                .flatMap(member -> Stream.of((ExecutableElement) member)
                        .filter(constructor -> constructor.getParameters().size() == components.size()))
                .filter(constructor -> range(0, components.size())
                        .allMatch(index -> ctx.isSameType(
                                constructor.getParameters().get(index).asType(), components.get(index))))
                .findFirst();
    }

    @VisibleForTesting
    Shape shape(
            final int order,
            final TypeUse target,
            final TypeElement element,
            final ExecutableElement constructor,
            final Map<String, ExecutableElement> setters,
            final ResolveCtx ctx) {
        final var parameters = constructor.getParameters().stream()
                .map(parameter -> Property.required(
                        parameter.getSimpleName().toString(), ctx.typeUse(parameter.asType(), parameter)))
                .collect(toUnmodifiableList());
        final var assembly = new ObjectAssembly(target, element, parameters, setters, ctx);
        return Shape.of(order, assembly.properties(), assembly::rule);
    }

    @VisibleForTesting
    String tooMany(final TypeElement element, final List<ExecutableElement> constructors) {
        final var name = element.getSimpleName().toString();
        final var signatures = constructors.stream()
                .map(constructor -> name
                        + constructor.getParameters().stream()
                                .map(parameter -> parameter.asType().toString())
                                .collect(joining(", ", "(", ")")))
                .collect(joining(" and "));
        return name + " has more than one constructor: " + signatures + ". Add a method of your own that creates it";
    }
}
