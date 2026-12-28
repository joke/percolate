package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * A reader of a third-party annotation, {@code @Overlay}, that declares a mapping of all equal names through the sink
 * has the same effect as {@code @MapAll}.
 */
@Tag('integration')
class OverlayReaderSpec extends Specification {

    private static final List<String> TYPES = [
            'public record Current(String id, String name) {}',
            'public record Patch(String name) {}',
            'public record Human(String id, String name) {}',
    ]

    private static final String OVERLAY = '@io.github.joke.percolate.thirdparty.Overlay'

    def 'a mapping over a second object has the effect of a @MapAll with this over'() {
        expect:
        source(OVERLAY + '(patch = "patch", base = "current") Human map(Current current, Patch patch);') ==
                source('@MapAll(source = "patch", over = "current") Human map(Current current, Patch patch);')
    }

    def 'a mapping without a second object has the effect of a @MapAll'() {
        expect:
        source(OVERLAY + '(patch = "current") Human map(Current current);') ==
                source('@MapAll(source = "current") Human map(Current current);')
    }

    private static String source(final String method) {
        def mapper = "@Mapper public interface TheMapper { ${method} }".toString()
        def compilation = compile([], [mapper] + TYPES)
        assert errors(compilation) == []
        generated(compilation)
    }
}
