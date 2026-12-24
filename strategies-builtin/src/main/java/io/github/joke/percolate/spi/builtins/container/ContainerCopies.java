package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Container.UnarySnippet;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;
import lombok.experimental.UtilityClass;

// The containers that percolate copies, and the code of each copy (design D5 of change element-nullness). It is the one
// place that knows these types: ContainerCopy makes an offer for them and DirectAssign makes none, so a target has
// exactly one of the two offers. Each copy keeps the order of the source.
@UtilityClass
public class ContainerCopies {

    private static final Map<String, Class<?>> COPIES = Map.of(
            "java.util.List", ArrayList.class,
            "java.util.Collection", ArrayList.class,
            "java.util.Set", LinkedHashSet.class,
            "java.util.Map", LinkedHashMap.class);

    // The code that copies a value of type, or empty if percolate passes on such a value.
    public static Optional<UnarySnippet> copyCode(final TypeMirror type, final ResolveCtx ctx) {
        if (ctx.isArray(type)) {
            return Optional.of(array -> CodeBlock.of("$L$Z.clone()", array));
        }
        return ctx.asTypeElement(type)
                .map(element -> COPIES.get(element.getQualifiedName().toString()))
                .map(copy -> container -> CodeBlock.of("new $T<>($L)", copy, container));
    }
}
