package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import javax.lang.model.type.TypeMirror;
import lombok.experimental.UtilityClass;

// The containers that percolate copies, and the code of each copy (design D5 of change element-nullness): each
// Sequence that states a copy, and Collection and Map. ContainerCopy makes an offer for
// them and DirectAssign makes none, so a value of such a type has exactly one of the two offers. Each copy
// keeps the order of the source.
//
@UtilityClass
public class ContainerCopies {

    private static final Map<String, Class<?>> COPIES = Map.of(
            "java.util.Collection", ArrayList.class,
            "java.util.Map", LinkedHashMap.class);

    // The code that copies a value of type, or empty if percolate passes on such a value.
    public static Optional<UnaryOperator<CodeBlock>> copyCode(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.containers().stream()
                .filter(container -> container instanceof Sequence && container.matches(type, ctx))
                .findFirst()
                .map(Sequence.class::cast)
                .filter(sequence -> sequence.copy(CodeBlock.of("")).isPresent())
                .<UnaryOperator<CodeBlock>>map(
                        sequence -> value -> sequence.copy(value).orElseThrow())
                .or(() -> ctx.asTypeElement(type)
                        .map(element -> COPIES.get(element.getQualifiedName().toString()))
                        .map(copy -> value -> CodeBlock.of("new $T<>($L)", copy, value)));
    }
}
