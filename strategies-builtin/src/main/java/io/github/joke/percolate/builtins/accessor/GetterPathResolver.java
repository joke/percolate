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
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.PropertyNames.getterProperty;
import static io.github.joke.percolate.builtins.PropertyNames.isBoolean;
import static io.github.joke.percolate.builtins.PropertyNames.method;
import static io.github.joke.percolate.builtins.accessor.Members.noArgMethods;
import static io.github.joke.percolate.spi.Weights.STEP_GETTER;

// Reads one segment of a source path with a JavaBeans getter (getX(), or boolean isX()) of the parent type. The
// and its code parent.getX(). The nullness of the value is that of the getter, read at its declaration.
@AutoService(Extension.class)
@NoArgsConstructor
public final class GetterPathResolver implements Accessor {

    @Override
    public Stream<Read> accessors(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        final var getterName = method("get", segment);
        final var isName = method("is", segment);
        return noArgMethods(parent, ctx)
                .filter(method -> !method.isStatic() && matches(method, getterName, isName, ctx))
                .findFirst()
                .map(this::read)
                .stream();
    }

    @Override
    public Stream<String> segments(final TypeUse parent, final ResolveCtx ctx) {
        return ctx.members(parent).flatMap(member -> segment(member, ctx).stream());
    }

    // The segment that member answers to, or empty.
    @VisibleForTesting
    Optional<String> segment(final Member member, final ResolveCtx ctx) {
        return member.isMethod() && !member.isStatic() && member.getParameters().isEmpty()
                ? getterProperty(member, ctx)
                : Optional.empty();
    }

    @VisibleForTesting
    Read read(final Member method) {
        final var methodName = method.getName();
        final Codegen codegen = code -> CodeBlock.of("$L$Z.$N()", code.value(), methodName);
        return Read.of(method, methodName + "()", STEP_GETTER, codegen);
    }

    @VisibleForTesting
    boolean matches(final Member method, final String getterName, final String isName, final ResolveCtx ctx) {
        return method.getName().equals(getterName) || (method.getName().equals(isName) && isBoolean(method, ctx));
    }
}
