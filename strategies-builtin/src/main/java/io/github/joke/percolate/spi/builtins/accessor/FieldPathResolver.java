package io.github.joke.percolate.spi.builtins.accessor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP_FIELD;

// Reads one segment of a source path from a visible field (accessible, not static) of the parent type. The base class
// The code is parent.field. The nullness of the value is that of the field, read at its declaration.
@AutoService(Extension.class)
@NoArgsConstructor
public final class FieldPathResolver implements Accessor {

    @Override
    public Stream<Read> accessors(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return ctx
                .members(parent)
                .filter(member -> isVisibleField(member) && member.getName().equals(segment))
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
        return isVisibleField(member) ? Optional.of(member.getName()) : Optional.empty();
    }

    @VisibleForTesting
    Read read(final Member field) {
        final var name = field.getName();
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L$Z.$N", inputs.single(), name);
        return new Read("." + name, STEP_FIELD, codegen, field.getType())
                .at(Subjects.of(field.getElement(), null, null));
    }

    @VisibleForTesting
    boolean isVisibleField(final Member member) {
        return member.isField() && !member.isStatic();
    }
}
