package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The sequence reactor.core.publisher.Flux. Its elements are mapped on a Flux, so that nothing blocks. It reads a
// collection or an array itself, and takes the elements of a Stream. A Flux cannot contain null.
@AutoService(Extension.class)
@NoArgsConstructor
public final class FluxContainer implements Sequence {

    static final String FLUX = "reactor.core.publisher.Flux";

    // By name, so that the processor path needs no reactor-core.
    private static final ClassName TYPE = ClassName.get("reactor.core.publisher", "Flux");
    static final String STREAM = "java.util.stream.Stream";

    // tag::content[]
    @Override
    public String typeName() {
        return FLUX;
    }

    @Override
    public String intermediate() {
        return FLUX;
    }

    // A collection and an array are read again for each subscriber. Each other source opens itself: only it knows how
    // its elements are read. The iterator of an Iterable that is no Collection can give something else.
    @Override
    public Optional<Codegen> read(final TypeUse source, final ResolveCtx ctx) {
        if (ctx.isArray(source)) {
            return Optional.of(code -> CodeBlock.of("$T.fromArray($L)", TYPE, code.value()));
        }
        return Optional.<Codegen>of(code -> CodeBlock.of("$T.fromIterable($L)", TYPE, code.value()))
                .filter(code -> ctx.isAssignableToNamed(source, "java.util.Collection"));
    }

    @Override
    public Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        if (STREAM.equals(intermediate)) {
            return Optional.of(code -> CodeBlock.of("$T.fromStream($L)", TYPE, code.value()));
        }
        return Optional.<Codegen>of(CodeContext::value).filter(code -> FLUX.equals(intermediate));
    }

    @Override
    public Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        return code -> just(code.value(), target.argument(0), ctx);
    }

    // An array needs the type argument, else its components are the elements of a varargs call.
    @VisibleForTesting
    CodeBlock just(final CodeBlock value, final TypeUse element, final ResolveCtx ctx) {
        return ctx.isArray(element)
                ? CodeBlock.of("$T.<$T>just($L)", TYPE, element.getType(), value)
                : CodeBlock.of("$T.just($L)", TYPE, value);
    }

    @Override
    public boolean acceptsNullElements() {
        return false;
    }
    // end::content[]
}
