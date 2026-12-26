package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ArrayTypeName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.spi.Container;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Arrays;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.container.StreamContainer.STREAM;

// The sequence of an array. It has no declaration.
@AutoService(Container.class)
@NoArgsConstructor
public final class ArrayContainer implements Sequence {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isArray(type);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public CodeBlock open(final CodeBlock sequence) {
        return CodeBlock.of("$T.stream($L)", Arrays.class, sequence);
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(intermediate)
                .filter(STREAM::equals)
                .map(name -> CodeBlock.of("$L$Z.toArray($T[]::new)", elements, componentOf(target, ctx)));
    }

    // Java creates no array of a type with type arguments, so the array has the erasure of the element.
    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse element, final ResolveCtx ctx) {
        final var component = ctx.erasure(element.getType());
        return ctx.isArray(component)
                ? CodeBlock.of("new $T {$L}", ArrayTypeName.of(TypeName.get(component)), value)
                : CodeBlock.of("new $T[] {$L}", component, value);
    }

    @Override
    public Optional<CodeBlock> copy(final CodeBlock sequence) {
        return Optional.of(CodeBlock.of("$L$Z.clone()", sequence));
    }

    @VisibleForTesting
    TypeMirror componentOf(final TypeUse target, final ResolveCtx ctx) {
        return ctx.erasure(target.argument(0).getType());
    }
}
