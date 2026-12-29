package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Construction;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.member;
import static io.github.joke.percolate.spi.Property.required;
import static io.github.joke.percolate.spi.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.Shape.BUILDER;
import static io.github.joke.percolate.spi.Weights.STEP;
import static java.util.stream.Collectors.toUnmodifiableList;

// tag::strategy[]
public final class StaticFactory implements Construction {

    // For the error about a type that has no form at all.
    @Override
    public Optional<String> unavailable(final TypeUse target, final ResolveCtx ctx) {
        return Optional.of("it has no static method of");
    }

    @Override
    public Stream<Shape> constructions(final TypeUse target, final ResolveCtx ctx) {
        return ctx.asTypeElement(target.getType()).stream().flatMap(type -> ctx.members(target)
                .filter(member -> member.isMethod() && member.isStatic())
                .filter(member -> "of".equals(member.getName()))
                .map(factory -> shape(type, factory)));
    }

    // Each parameter of the factory is a property that the author has to supply.
    @VisibleForTesting
    Shape shape(final TypeElement type, final Member factory) {
        final var properties = factory.getParameters().stream()
                .map(parameter -> required(parameter.getName(), parameter.getType()))
                .collect(toUnmodifiableList());
        // Before the order of a builder, so that the factory wins over each built-in form.
        return Shape.of(BUILDER - 1, properties, supplied -> rule(type, properties));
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
