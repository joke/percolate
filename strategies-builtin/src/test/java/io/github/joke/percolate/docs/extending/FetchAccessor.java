package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Weights.STEP_METHOD;
import static java.lang.Character.toUpperCase;

// tag::accessor[]
// Reads the segment x of a path with the method fetchX() of the parent.
public final class FetchAccessor implements Accessor {

    @Override
    public Stream<Read> accessors(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        final var name = "fetch" + toUpperCase(segment.charAt(0)) + segment.substring(1);
        return ctx.members(parent)
                .filter(member -> member.isMethod()
                        && !member.isStatic()
                        && member.getParameters().isEmpty())
                .filter(member -> name.equals(member.getName()))
                .map(this::read);
    }

    Read read(final Member method) {
        final var name = method.getName();
        return new Read(
                        name + "()",
                        STEP_METHOD,
                        inputs -> CodeBlock.of("$L$Z.$N()", inputs.single(), name),
                        method.getType())
                // An error about this read then points at the method.
                .at(Subjects.of(method.getElement(), null, null));
    }
}
// end::accessor[]
