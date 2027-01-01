package io.github.joke.percolate.builtins.accessor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.accessor.Accessor;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.PropertyNames.getterProperty;
import static io.github.joke.percolate.builtins.accessor.Members.noArgMethods;
import static io.github.joke.percolate.spi.Weights.STEP_METHOD;
import static javax.lang.model.type.TypeKind.VOID;

// Reads one segment of a source path with a method without parameters that has the name of the segment, such as
// value().
// method and its code parent.value(). The nullness of the value is that of the method, read at its declaration.
@AutoService(Extension.class)
@NoArgsConstructor
public final class MethodPathResolver implements Accessor {

    // A class can declare these again, but an author does not look for them in a list of properties.
    private static final Set<String> OBJECT_METHODS = Set.of("clone", "hashCode", "toString");

    @Override
    public Stream<Read> accessors(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return noArgMethods(parent, ctx)
                .filter(method -> !method.isStatic() && method.getName().equals(segment))
                .findFirst()
                .map(this::read)
                .stream();
    }

    // A getter is listed under its property, and a method without a result is not read.
    @Override
    public Stream<String> segments(final TypeUse parent, final ResolveCtx ctx) {
        return ctx.members(parent).flatMap(member -> segment(member, ctx).stream());
    }

    // The segment that member answers to, or empty.
    @VisibleForTesting
    Optional<String> segment(final Member member, final ResolveCtx ctx) {
        return Optional.of(member)
                .filter(method -> method.isMethod() && method.getParameters().isEmpty() && !method.isStatic())
                .filter(method -> ctx.kind(method.getType()) != VOID)
                .filter(method -> getterProperty(method, ctx).isEmpty())
                .map(Member::getName)
                .filter(name -> !OBJECT_METHODS.contains(name));
    }

    @VisibleForTesting
    Read read(final Member method) {
        final var name = method.getName();
        final Codegen codegen = code -> CodeBlock.of("$L$Z.$N()", code.value(), name);
        return Read.of(method, name + "()", STEP_METHOD, codegen);
    }
}
