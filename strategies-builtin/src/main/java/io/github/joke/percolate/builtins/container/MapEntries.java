package io.github.joke.percolate.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Body;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import java.util.Map;
import java.util.function.UnaryOperator;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The code of a map mapping: a stream of the entries, collected into the class that the supplier creates. A loop would
// need a helper method with each value from around it.
@RequiredArgsConstructor
class MapEntries implements Codegen {

    private final TypeMirror result;
    private final CodeBlock supplier;
    private final UnaryOperator<CodeBlock> finished;

    // The names are asked before the bodies, so a step inside of a body gets other ones.
    @Override
    public CodeBlock render(final CodeContext code) {
        final var source = code.value();
        final var map = code.newName(result);
        final var entry = code.newName("entry");
        final var key = code.body("key", CodeBlock.of("$N.getKey()", entry));
        final var value = code.body("value", CodeBlock.of("$N.getValue()", entry));
        return finished.apply(CodeBlock.of(
                "$L$Z.entrySet()$Z.stream()$Z.<$T>collect($L, $L, $T::putAll)",
                source,
                result,
                supplier,
                put(map, entry, key, value),
                Map.class));
    }

    @VisibleForTesting
    CodeBlock put(final String map, final String entry, final Body key, final Body value) {
        final var call = CodeBlock.of("$N.put($L, $L)", map, key.value(), value.value());
        if (key.declarations().isEmpty() && value.declarations().isEmpty()) {
            return CodeBlock.of("($N, $N) -> $L", map, entry, call);
        }
        return CodeBlock.builder()
                .add("($N, $N) -> {\n$>$]", map, entry)
                .add(key.declarations())
                .add(value.declarations())
                .addStatement("$L", call)
                .add("$[$<}")
                .build();
    }
}
