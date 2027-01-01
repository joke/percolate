package io.github.joke.percolate.builtins.accessor;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

@UtilityClass
public class Members {

    /** The methods of {@code type} without parameters. */
    public static Stream<Member> noArgMethods(final TypeUse type, final ResolveCtx ctx) {
        return ctx.members(type)
                .filter(member -> member.isMethod() && member.getParameters().isEmpty());
    }
}
