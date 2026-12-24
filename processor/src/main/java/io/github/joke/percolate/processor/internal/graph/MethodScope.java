package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.ResolvedMethod;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.joining;
import static lombok.AccessLevel.PRIVATE;

// A method scope's identity is its .method alone (design D5 of change decouple-engine-from-strategy-semantics)
// — two instances for the same method are the same scope regardless of which InputDecls they were built with,
// so scope dedup (used pervasively as a map key) is unaffected by how a caller constructed it. MethodScope
// itself reads no annotation and holds no resolver: its declarations arrive already resolved, built by whoever
// seeds the method's scope.
@Value
public class MethodScope implements Scope {

    ResolvedMethod method;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    List<InputDecl> declarations;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @Getter(value = PRIVATE, lazy = true)
    String encoded = signature();

    // A map-key-only scope carrying no input declarations; never call .inputDecls() on this instance.
    public MethodScope(final ResolvedMethod method) {
        this(method, List.of());
    }

    // The scope actually used during expansion: declarations is one resolved InputDecl per parameter.
    public MethodScope(final ResolvedMethod method, final List<InputDecl> declarations) {
        this.method = method;
        this.declarations = List.copyOf(declarations);
    }

    @Override
    public String encode() {
        return getEncoded();
    }

    @VisibleForTesting
    String signature() {
        final var name = method.getMethod().getSimpleName().toString();
        final var paramTypes =
                method.getParameterTypes().stream().map(Object::toString).collect(joining(","));
        return name + "(" + paramTypes + ")";
    }

    @Override
    public Optional<Scope> parent() {
        return Optional.of(MapperScope.INSTANCE);
    }

    @Override
    public Stream<InputDecl> inputDecls() {
        return declarations.stream();
    }
}
