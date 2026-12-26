package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Shape.SETTERS;
import static javax.lang.model.element.ElementKind.CLASS;
import static javax.lang.model.element.Modifier.ABSTRACT;

// The form of a JavaBean: a constructor without parameters, and then one setter for each property.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class SetterAssembly implements ExpansionStrategy {

    @Override
    public Stream<Shape> shapes(final TypeUse target, final ResolveCtx ctx) {
        return ctx
                .asTypeElement(target.getType())
                .filter(element -> isInstantiable(element) && hasNoArgConstructor(element, ctx))
                .map(element -> shape(target, element, ctx))
                .stream();
    }

    @VisibleForTesting
    Shape shape(final TypeUse target, final TypeElement element, final ResolveCtx ctx) {
        final var assembly = new ObjectAssembly(target, element, List.of(), Setters.of(element, ctx), ctx);
        return Shape.of(SETTERS, assembly.properties(), assembly::rule);
    }

    // A bean must be a concrete class: an interface has no constructor at all, and an abstract class cannot be
    // instantiated even when it declares one.
    @VisibleForTesting
    boolean isInstantiable(final TypeElement element) {
        return element.getKind() == CLASS && !element.getModifiers().contains(ABSTRACT);
    }

    @VisibleForTesting
    boolean hasNoArgConstructor(final TypeElement element, final ResolveCtx ctx) {
        return ctx.membersOf(element)
                .filter(ctx::isConstructor)
                .filter(member -> !ctx.isPrivate(member))
                .anyMatch(member -> ((ExecutableElement) member).getParameters().isEmpty());
    }
}
