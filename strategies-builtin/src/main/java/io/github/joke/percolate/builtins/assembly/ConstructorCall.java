package io.github.joke.percolate.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.construction.Shape;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.construction.Property.required;
import static io.github.joke.percolate.spi.construction.Shape.CONSTRUCTOR;
import static io.github.joke.percolate.spi.construction.Shape.refused;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.element.ElementKind.CLASS;

// The two forms with a constructor that has parameters: the canonical constructor of a record, and the only accessible
// constructor of a class, with setters for the other properties. A class with more than one constructor and none
// without
// parameters cannot be built, because no rule selects one of them without the declarations.
@AutoService(Extension.class)
@NoArgsConstructor
public final class ConstructorCall implements Construction {

    // ElementKind.RECORD does not exist in the Java 11 API of this module.
    private static final String RECORD_KIND = "RECORD";

    @Override
    public Stream<Shape> constructions(final TypeUse target, final ResolveCtx ctx) {
        return ctx.asTypeElement(target).flatMap(element -> shapeOf(target, element, ctx)).stream();
    }

    @Override
    public Optional<String> unavailable(final TypeUse target, final ResolveCtx ctx) {
        return Optional.of("it is no record and has no accessible constructor");
    }

    @VisibleForTesting
    Optional<Shape> shapeOf(final TypeUse target, final TypeElement element, final ResolveCtx ctx) {
        if (isRecord(element)) {
            return canonical(target, ctx)
                    .map(constructor -> shape(Shape.RECORD, target, element, constructor, Map.of(), ctx));
        }
        return element.getKind() == CLASS
                ? classShape(target, element, constructors(target, ctx), ctx)
                : Optional.empty();
    }

    @VisibleForTesting
    boolean isRecord(final TypeElement element) {
        return RECORD_KIND.equals(element.getKind().name());
    }

    // A class with a constructor without parameters has the form of a bean instead.
    @VisibleForTesting
    Optional<Shape> classShape(
            final TypeUse target, final TypeElement element, final List<Member> constructors, final ResolveCtx ctx) {
        if (constructors.stream()
                .anyMatch(constructor -> constructor.getParameters().isEmpty())) {
            return Optional.empty();
        }
        if (constructors.stream().skip(1).findAny().isPresent()) {
            return Optional.of(refused(CONSTRUCTOR, tooMany(element, constructors)));
        }
        return constructors.stream()
                .findFirst()
                .map(constructor -> shape(CONSTRUCTOR, target, element, constructor, Setters.of(target, ctx), ctx));
    }

    @VisibleForTesting
    List<Member> constructors(final TypeUse target, final ResolveCtx ctx) {
        return ctx.members(target).filter(Member::isConstructor).collect(toUnmodifiableList());
    }

    // The constructor whose parameters have the types of the components, in their order. The components are the
    // instance fields of the record.
    @VisibleForTesting
    Optional<Member> canonical(final TypeUse target, final ResolveCtx ctx) {
        final var components = ctx.everyMember(target)
                .filter(member -> member.isField() && !member.isStatic())
                .map(Member::getType)
                .collect(toUnmodifiableList());
        return constructors(target, ctx).stream()
                .filter(constructor -> constructor.getParameters().size() == components.size())
                .filter(constructor -> range(0, components.size())
                        .allMatch(index -> ctx.isSameType(
                                constructor.getParameters().get(index).getType(), components.get(index))))
                .findFirst();
    }

    @VisibleForTesting
    Shape shape(
            final int order,
            final TypeUse target,
            final TypeElement element,
            final Member constructor,
            final Map<String, List<Member>> setters,
            final ResolveCtx ctx) {
        final var parameters = range(0, constructor.getParameters().size())
                .mapToObj(index -> parameter(constructor, index))
                .collect(toUnmodifiableList());
        final var assembly = new ObjectAssembly(target, element, parameters, setters);
        return Shape.of(order, assembly.properties(), assembly::rule);
    }

    // One parameter of the constructor as a property that the object cannot be made without.
    @VisibleForTesting
    Property parameter(final Member constructor, final int index) {
        final var parameter = constructor.getParameters().get(index);
        final var property = required(parameter.getName(), parameter.getType());
        return declaration(constructor, index)
                .map(element -> property.at(Subjects.of(element, null, null)))
                .orElse(property);
    }

    @VisibleForTesting
    Optional<Element> declaration(final Member constructor, final int index) {
        return Optional.ofNullable(constructor.getElement())
                .filter(ExecutableElement.class::isInstance)
                .map(element -> ((ExecutableElement) element).getParameters().get(index));
    }

    @VisibleForTesting
    String tooMany(final TypeElement element, final List<Member> constructors) {
        final var name = element.getSimpleName().toString();
        final var signatures = constructors.stream()
                .map(constructor -> name
                        + constructor.getParameters().stream()
                                .map(parameter -> parameter.getType().getType().toString())
                                .collect(joining(", ", "(", ")")))
                .collect(joining(" and "));
        return name + " has more than one constructor: " + signatures + ". Add a method of your own that creates it";
    }
}
