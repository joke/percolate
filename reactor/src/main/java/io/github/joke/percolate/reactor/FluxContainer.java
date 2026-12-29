package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.NonNullContent;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;

// The sequence reactor.core.publisher.Flux. Its elements are mapped on a Flux, so that nothing blocks. It reads a
// collection or an array itself, and takes the elements of a Stream. A Flux cannot contain null.
@AutoService({Extension.class, NonNullContent.class})
@NoArgsConstructor
public final class FluxContainer implements Sequence, NonNullContent {

    static final String FLUX = "reactor.core.publisher.Flux";

    // By name, so that the processor path needs no reactor-core.
    private static final ClassName TYPE = ClassName.get("reactor.core.publisher", "Flux");
    static final String STREAM = "java.util.stream.Stream";

    // tag::content[]
    // A Flux never contains null, so an element type that declares no nullness is NON_NULL.
    @Override
    public Set<String> typeNames() {
        return Set.of(FLUX);
    }

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isType(type, FLUX);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(FLUX));
    }

    @Override
    public String intermediate() {
        return FLUX;
    }

    // A collection and an array are read again for each subscriber. Each other source opens itself: only it knows how
    // its elements are read. The iterator of an Iterable that is no Collection can give something else.
    @Override
    public Optional<CodeBlock> read(final CodeBlock sequence, final TypeUse source, final ResolveCtx ctx) {
        if (ctx.isArray(source.getType())) {
            return Optional.of(CodeBlock.of("$T.fromArray($L)", TYPE, sequence));
        }
        return Optional.of(CodeBlock.of("$T.fromIterable($L)", TYPE, sequence))
                .filter(code -> ctx.isCollection(source.getType()));
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        if (STREAM.equals(intermediate)) {
            return Optional.of(CodeBlock.of("$T.fromStream($L)", TYPE, elements));
        }
        return Optional.of(elements).filter(code -> FLUX.equals(intermediate));
    }

    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        final var element = target.argument(0);
        // just takes an array as a list of elements, unless the type argument says that it is one element.
        return ctx.isArray(element.getType())
                ? CodeBlock.of("$T.<$T>just($L)", TYPE, element.getType(), value)
                : CodeBlock.of("$T.just($L)", TYPE, value);
    }

    @Override
    public boolean acceptsNullElements() {
        return false;
    }
    // end::content[]
}
