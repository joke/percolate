package io.github.joke.percolate.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.construction.Shape;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.construction.Shape.SETTERS;
import static javax.lang.model.element.ElementKind.CLASS;

// The form of a JavaBean: a constructor without parameters, and then one setter for each property.
@AutoService(Extension.class)
@NoArgsConstructor
public final class SetterAssembly implements Construction {

    @Override
    public Stream<Shape> constructions(final TypeUse target, final ResolveCtx ctx) {
        return ctx
                .asTypeElement(target)
                .filter(element -> element.getKind() == CLASS && hasNoArgConstructor(target, ctx))
                .map(element -> shape(target, element, ctx))
                .stream();
    }

    @VisibleForTesting
    Shape shape(final TypeUse target, final TypeElement element, final ResolveCtx ctx) {
        final var assembly = new ObjectAssembly(target, element, List.of(), Setters.of(target, ctx));
        return Shape.of(SETTERS, assembly.properties(), assembly::rule);
    }

    @VisibleForTesting
    boolean hasNoArgConstructor(final TypeUse target, final ResolveCtx ctx) {
        return ctx.members(target)
                .anyMatch(member ->
                        member.isConstructor() && member.getParameters().isEmpty());
    }
}
