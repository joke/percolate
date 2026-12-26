package io.github.joke.percolate.spi.builtins.accessor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP_METHOD;
import static io.github.joke.percolate.spi.builtins.accessor.Members.asNoArgMethod;
import static io.github.joke.percolate.spi.builtins.accessor.Members.declaredMembersOf;
import static io.github.joke.percolate.spi.builtins.accessor.Members.noArgMethodNamed;
import static java.util.regex.Pattern.compile;
import static javax.lang.model.type.TypeKind.VOID;

// Reads one segment of a source path with a method without parameters that has the name of the segment, such as
// value().
// The base class Accessor finds the parent type and handles a parent that can be null; this strategy gives only the
// method and its code parent.value(). The nullness of the value is that of the method, read at its declaration.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class MethodPathResolver extends Accessor {

    private static final Pattern GETTER = compile("(get|is)\\p{Lu}.*");

    // A class can declare these again, but an author does not look for them in a list of properties.
    private static final Set<String> OBJECT_METHODS = Set.of("clone", "hashCode", "toString");

    @Override
    @VisibleForTesting
    protected Optional<Step> accessor(final TypeElement parent, final String segment, final ResolveCtx ctx) {
        return declaredMembersOf(parent, ctx)
                .flatMap(member -> matchAccessor(member, segment, ctx).stream())
                .findFirst()
                .map(method -> step(method, segment));
    }

    // A getter is listed under its property, and a method without a result is not read.
    @Override
    @VisibleForTesting
    protected Optional<String> segment(final Element member, final ResolveCtx ctx) {
        return asNoArgMethod(member, ctx)
                .filter(method ->
                        !ctx.isStatic(method) && method.getReturnType().getKind() != VOID)
                .map(method -> method.getSimpleName().toString())
                .filter(name ->
                        !OBJECT_METHODS.contains(name) && !GETTER.matcher(name).matches());
    }

    @VisibleForTesting
    Step step(final ExecutableElement method, final String segment) {
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L$Z.$N()", inputs.single(), segment);
        return new Step(method.getReturnType(), method, segment + "()", STEP_METHOD, codegen);
    }

    @VisibleForTesting
    Optional<ExecutableElement> matchAccessor(final Element member, final String segment, final ResolveCtx ctx) {
        return noArgMethodNamed(member, segment, ctx);
    }
}
