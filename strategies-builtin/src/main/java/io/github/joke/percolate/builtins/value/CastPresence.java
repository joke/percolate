package io.github.joke.percolate.builtins.value;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.ParameterizedTypeName;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.code.Codegen.Form.INFERRED;

// A presence type as another one sees it when it adopts its value: a read whose type the compiler finds only from its
// place has a cast to the type that it gives. The other one puts the read inside of its own code, where the engine adds
// no cast. All other questions are those of the presence type itself.
@RequiredArgsConstructor
final class CastPresence implements Presence {

    private final Presence presence;

    // The type of the content of the container that is read.
    private final TypeName content;

    @Override
    public String typeName() {
        return presence.typeName();
    }

    @Override
    public boolean acceptsNull() {
        return presence.acceptsNull();
    }

    @Override
    public Codegen wrap() {
        return presence.wrap();
    }

    @Override
    public Codegen ofNullable() {
        return presence.ofNullable();
    }

    @Override
    public Optional<Codegen> valueOrNull() {
        return presence.valueOrNull().map(read -> cast(read, content));
    }

    @Override
    public Optional<Codegen> asOptional() {
        return presence.asOptional()
                .map(read -> cast(read, ParameterizedTypeName.get(ClassName.get(Optional.class), content)));
    }

    @Override
    public Optional<Codegen> withDefault(final Codegen value) {
        return presence.withDefault(value);
    }

    @Override
    public Codegen adopt(final Presence other) {
        return presence.adopt(other);
    }

    @Override
    public Codegen map() {
        return presence.map();
    }

    @Override
    public Codegen flatMap() {
        return presence.flatMap();
    }

    @VisibleForTesting
    Codegen cast(final Codegen read, final TypeName type) {
        return read.form() == INFERRED ? code -> CodeBlock.of("($T) $L", type, read.render(code)) : read;
    }
}
