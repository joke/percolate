package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.construction.Shape;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.construction.Property.required;
import static io.github.joke.percolate.spi.construction.Shape.BUILDER;
import static io.github.joke.percolate.spi.conversion.Premise.member;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.BUILD;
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
        return ctx.asTypeElement(target).stream().flatMap(type -> ctx.members(target)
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
        final Codegen code = context -> CodeBlock.of(
                "$T.of($L)",
                type,
                properties.stream()
                        .map(property -> context.value(property.getName()))
                        .collect(CodeBlock.joining(", ")));
        final var premises = properties.stream()
                .map(property -> member(property.getName(), property.getType()))
                .toArray(Premise[]::new);
        return Rule.of(BUILD, type.getSimpleName() + ".of", STEP, code, premises);
    }
}
// end::strategy[]
