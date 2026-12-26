package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.member;
import static io.github.joke.percolate.spi.Property.required;
import static io.github.joke.percolate.spi.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.Shape.BUILDER;
import static io.github.joke.percolate.spi.Weights.STEP;
import static java.util.stream.Collectors.toUnmodifiableList;

// tag::strategy[]
public final class StaticFactory implements ExpansionStrategy {

    @Override
    public Stream<Shape> shapes(final TypeUse target, final ResolveCtx ctx) {
        return ctx.asTypeElement(target.getType()).stream().flatMap(type -> ctx.membersOf(type)
                .filter(member -> ctx.isMethod(member) && ctx.isStatic(member) && !ctx.isPrivate(member))
                .map(ExecutableElement.class::cast)
                .filter(method -> method.getSimpleName().contentEquals("of"))
                .map(factory -> shape(type, factory, ctx)));
    }

    // Each parameter of the factory is a property that the author has to supply.
    @VisibleForTesting
    Shape shape(final TypeElement type, final ExecutableElement factory, final ResolveCtx ctx) {
        final var properties = factory.getParameters().stream()
                .map(parameter ->
                        required(parameter.getSimpleName().toString(), ctx.typeUse(parameter.asType(), parameter)))
                .collect(toUnmodifiableList());
        // Before the order of a builder, so that the factory wins over each built-in form.
        return Shape.of(BUILDER - 1, properties, names -> rule(type, properties));
    }

    @VisibleForTesting
    Rule rule(final TypeElement type, final List<Property> properties) {
        final OperationCodegen code = inputs -> CodeBlock.of(
                "$T.of($L)",
                type,
                properties.stream()
                        .map(property -> inputs.byName(property.getName()))
                        .collect(CodeBlock.joining(", ")));
        final var premises = properties.stream()
                .map(property -> member(property.getName(), property.getType()))
                .toArray(Premise[]::new);
        return Rule.of(BUILD, type.getSimpleName() + ".of", STEP, code, premises);
    }
}
// end::strategy[]
