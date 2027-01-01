package io.github.joke.percolate.builtins.roles;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionAnswer;
import io.github.joke.percolate.spi.conversion.ConversionStep;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.directive.DirectiveInput.scalar;
import static java.lang.ThreadLocal.withInitial;

/**
 * Test-only reader and conversion in one class. Its constructor reads a table that both roles use: the reader rejects a
 * key that the table does not have, and the conversion gives the text for the key. It counts each read of the table. It
 * is inert without {@link Code}.
 */
public final class CodeTableFixture implements DirectiveReader, Conversion {

    // Per thread, because a compilation runs on the thread of its test, and tests run in parallel.
    static final ThreadLocal<AtomicInteger> TABLE_READS = withInitial(AtomicInteger::new);

    private static final String KEY = "code";

    private final Map<String, String> table = readTable();

    @VisibleForTesting
    Map<String, String> readTable() {
        TABLE_READS.get().incrementAndGet();
        return Map.of("greeting", "hello");
    }

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        Optional.ofNullable(method.getAnnotation(Code.class)).ifPresent(code -> declare(method, code, sink));
    }

    @VisibleForTesting
    void declare(final ExecutableElement method, final Code code, final DirectiveSink sink) {
        final var subject = Subjects.of(method, null, null);
        final var path = List.of(code.target());
        sink.bind(path, List.of(), subject);
        if (table.containsKey(code.key())) {
            sink.input(path, scalar(KEY, code.key(), subject));
        } else {
            sink.reject(subject, "the table has no key " + code.key());
        }
    }

    @Override
    public Stream<ConversionAnswer> conversions(final Goal goal, final ResolveCtx ctx) {
        return goal.option(KEY).stream().flatMap(input -> input.getValue().stream()
                .map(key -> ConversionStep.constant(key, code -> CodeBlock.of("$S", table.get(key)))
                        .consuming(Set.of(input))));
    }
}
