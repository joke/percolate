package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;

// The sequence java.util.stream.Stream, on which the JDK sequences map their elements.
@AutoService(Extension.class)
@NoArgsConstructor
public final class StreamContainer implements Sequence {

    static final String STREAM = "java.util.stream.Stream";

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isStream(type);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(STREAM));
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(elements).filter(code -> STREAM.equals(intermediate));
    }

    // Stream.of takes an array as a stream of its elements, so an array needs ofNullable.
    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        final var isArray = ctx.isArray(target.argument(0).getType());
        return CodeBlock.of("$T.$N($L)", Stream.class, isArray ? "ofNullable" : "of", value);
    }
}
