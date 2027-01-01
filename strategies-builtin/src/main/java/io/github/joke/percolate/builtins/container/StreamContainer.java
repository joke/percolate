package io.github.joke.percolate.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The sequence java.util.stream.Stream, on which the JDK sequences map their elements.
@AutoService(Extension.class)
@NoArgsConstructor
public final class StreamContainer implements Sequence {

    static final String STREAM = "java.util.stream.Stream";

    @Override
    public String typeName() {
        return STREAM;
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        return Optional.<Codegen>of(CodeContext::value).filter(code -> STREAM.equals(intermediate));
    }

    @Override
    public Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        return code -> single(code.value(), target.argument(0), ctx);
    }

    // An array is one element, and not the elements of a varargs call.
    @VisibleForTesting
    CodeBlock single(final CodeBlock value, final TypeUse element, final ResolveCtx ctx) {
        return CodeBlock.of("$T.$N($L)", Stream.class, ctx.isArray(element) ? "ofNullable" : "of", value);
    }
}
