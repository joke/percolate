package io.github.joke.percolate.spi.builtins.accessor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP_GETTER;
import static io.github.joke.percolate.spi.builtins.accessor.Members.declaredMembersOf;
import static io.github.joke.percolate.spi.builtins.accessor.Members.noArgMethodNamed;
import static java.lang.Character.toUpperCase;
import static javax.lang.model.type.TypeKind.BOOLEAN;

// Reads one segment of a source path with a JavaBeans getter (getX(), or boolean isX()) of the parent type. The
// base class Accessor finds the parent type and handles a parent that can be null; this strategy gives only the getter
// and its code parent.getX(). The nullness of the value is that of the getter, read at its declaration.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class GetterPathResolver extends Accessor {

    @Override
    @VisibleForTesting
    protected Optional<Step> accessor(final TypeElement parent, final String segment, final ResolveCtx ctx) {
        final var getterName = "get" + capitalize(segment);
        final var isName = "is" + capitalize(segment);
        return declaredMembersOf(parent, ctx)
                .flatMap(member ->
                        matchGetter(member, getterName, ctx).or(() -> matchBooleanIs(member, isName, ctx)).stream())
                .findFirst()
                .map(this::step);
    }

    @VisibleForTesting
    Step step(final ExecutableElement method) {
        final var methodName = method.getSimpleName().toString();
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L$Z.$N()", inputs.single(), methodName);
        return new Step(method.getReturnType(), method, methodName + "()", STEP_GETTER, codegen);
    }

    @VisibleForTesting
    Optional<ExecutableElement> matchGetter(final Element member, final String getterName, final ResolveCtx ctx) {
        return noArgMethodNamed(member, getterName, ctx);
    }

    @VisibleForTesting
    Optional<ExecutableElement> matchBooleanIs(final Element member, final String isName, final ResolveCtx ctx) {
        return noArgMethodNamed(member, isName, ctx).filter(method -> isBooleanReturn(method, ctx));
    }

    @VisibleForTesting
    boolean isBooleanReturn(final ExecutableElement method, final ResolveCtx ctx) {
        final var returnType = method.getReturnType();
        return ctx.kind(returnType) == BOOLEAN || "java.lang.Boolean".equals(ctx.qualifiedName(returnType));
    }

    // One return, so the empty case is not a second return statement indistinguishable from returning "".
    @VisibleForTesting
    String capitalize(final String segment) {
        return segment.isEmpty() ? segment : toUpperCase(segment.charAt(0)) + segment.substring(1);
    }
}
