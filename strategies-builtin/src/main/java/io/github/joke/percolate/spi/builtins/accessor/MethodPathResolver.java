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
import java.util.Set;
import java.util.regex.Pattern;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP_METHOD;
import static io.github.joke.percolate.spi.builtins.accessor.Members.noArgMethods;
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
    protected Optional<Step> accessor(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return noArgMethods(parent, ctx)
                .filter(method -> !method.isStatic() && method.getName().equals(segment))
                .findFirst()
                .map(this::step);
    }

    // A getter is listed under its property, and a method without a result is not read.
    @Override
    @VisibleForTesting
    protected Optional<String> segment(final Member member, final ResolveCtx ctx) {
        return Optional.of(member)
                .filter(method -> method.isMethod() && method.getParameters().isEmpty() && !method.isStatic())
                .filter(method -> ctx.kind(method.getType().getType()) != VOID)
                .map(Member::getName)
                .filter(name ->
                        !OBJECT_METHODS.contains(name) && !GETTER.matcher(name).matches());
    }

    @VisibleForTesting
    Step step(final Member method) {
        final var name = method.getName();
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L$Z.$N()", inputs.single(), name);
        return new Step(method.getType(), name + "()", STEP_METHOD, codegen)
                .at(Subjects.of(method.getElement(), null, null));
    }
}
