package io.github.joke.percolate.spi.builtins.accessor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP_GETTER;
import static io.github.joke.percolate.spi.builtins.accessor.Members.noArgMethods;
import static java.lang.Character.isUpperCase;
import static java.lang.Character.toLowerCase;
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
    protected Optional<Step> accessor(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        final var getterName = "get" + capitalize(segment);
        final var isName = "is" + capitalize(segment);
        return noArgMethods(parent, ctx)
                .filter(method -> !method.isStatic() && matches(method, getterName, isName, ctx))
                .findFirst()
                .map(this::step);
    }

    @Override
    @VisibleForTesting
    protected Optional<String> segment(final Member member, final ResolveCtx ctx) {
        return member.isMethod() && member.getParameters().isEmpty() ? getterSegment(member, ctx) : Optional.empty();
    }

    // The name of the property that the method reads, if it is a getter.
    @VisibleForTesting
    Optional<String> getterSegment(final Member method, final ResolveCtx ctx) {
        final var name = method.getName();
        if (hasPrefix(name, "get")) {
            return Optional.of(decapitalize(name.substring("get".length())));
        }
        return hasPrefix(name, "is") && isBooleanReturn(method, ctx)
                ? Optional.of(decapitalize(name.substring("is".length())))
                : Optional.empty();
    }

    @VisibleForTesting
    boolean hasPrefix(final String name, final String prefix) {
        return name.length() > prefix.length() && name.startsWith(prefix) && isUpperCase(name.charAt(prefix.length()));
    }

    @VisibleForTesting
    String decapitalize(final String name) {
        return name.length() > 1 && isUpperCase(name.charAt(1))
                ? name
                : toLowerCase(name.charAt(0)) + name.substring(1);
    }

    @VisibleForTesting
    Step step(final Member method) {
        final var methodName = method.getName();
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L$Z.$N()", inputs.single(), methodName);
        return new Step(method.getType(), methodName + "()", STEP_GETTER, codegen)
                .at(Subjects.of(method.getElement(), null, null));
    }

    @VisibleForTesting
    boolean matches(final Member method, final String getterName, final String isName, final ResolveCtx ctx) {
        return method.getName().equals(getterName) || (method.getName().equals(isName) && isBooleanReturn(method, ctx));
    }

    @VisibleForTesting
    boolean isBooleanReturn(final Member method, final ResolveCtx ctx) {
        final var returnType = method.getType().getType();
        return ctx.kind(returnType) == BOOLEAN || "java.lang.Boolean".equals(ctx.qualifiedName(returnType));
    }

    // One return, so the empty case is not a second return statement indistinguishable from returning "".
    @VisibleForTesting
    String capitalize(final String segment) {
        return segment.isEmpty() ? segment : toUpperCase(segment.charAt(0)) + segment.substring(1);
    }
}
