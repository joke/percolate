package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.EntryCodegen;
import io.github.joke.percolate.spi.EntryRenderContext;
import java.util.Map;
import java.util.function.UnaryOperator;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The code of a map mapping: a stream of the entries, collected into the class that the supplier creates. A loop would
// need a helper method with each value from around it.
@RequiredArgsConstructor
class MapEntries implements EntryCodegen {

    private final TypeMirror result;
    private final CodeBlock supplier;
    private final UnaryOperator<CodeBlock> finished;

    @Override
    public CodeBlock key(final String entry) {
        return CodeBlock.of("$N.getKey()", entry);
    }

    @Override
    public CodeBlock value(final String entry) {
        return CodeBlock.of("$N.getValue()", entry);
    }

    // The type argument is necessary: without it, javac finds a map of Object for a map in a list. Not toMap of the
    // collectors, which throws for a null value and for equal keys.
    @Override
    public CodeBlock weave(final EntryRenderContext context) {
        return finished.apply(CodeBlock.of(
                "$L$Z.entrySet()$Z.stream()$Z.<$T>collect($L, $L, $T::putAll)",
                context.source(),
                result,
                supplier,
                put(context),
                Map.class));
    }

    // The lambda that puts one converted entry into the result. It has a block if a body has local variables.
    @VisibleForTesting
    CodeBlock put(final EntryRenderContext context) {
        final var key = context.key();
        final var value = context.value();
        final var call = CodeBlock.of("$N.put($L, $L)", context.result(), key.getValue(), value.getValue());
        if (key.getDeclarations().isEmpty() && value.getDeclarations().isEmpty()) {
            return CodeBlock.of("($N, $N) -> $L", context.result(), context.entry(), call);
        }
        return CodeBlock.builder()
                .add("($N, $N) -> {\n$>$]", context.result(), context.entry())
                .add(key.getDeclarations())
                .add(value.getDeclarations())
                .addStatement("$L", call)
                .add("$[$<}")
                .build();
    }
}
