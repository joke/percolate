package io.github.joke.percolate.spi.builtins.selection

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * An option counts only if the generated code uses it. Two constructors declare the same name with different types. The
 * cheap one takes the date itself, so the format that only the other one uses has no effect.
 */
@Tag('integration')
class RejectedRouteOptionSpec extends Specification {

    def 'a format that only the rejected constructor uses has no effect, with the constructors #order'() {
        def mapper = JavaFileObjects.forSourceLines('test.EventMapper', """
            package test;
            import io.github.joke.percolate.Map;
            import io.github.joke.percolate.Mapper;
            import java.time.LocalDate;
            import org.jspecify.annotations.NullMarked;
            @NullMarked @Mapper
            interface EventMapper {
                @Map(target = "day", source = "day", format = "yyyy")
                Event map(LocalDate day);
            }
            class Event { ${constructors.join(' ')} }
            """)

        when:
        def compilation = PercolateCompiler.compile(mapper)

        then:
        0 * _

        expect:
        compilation.errors()*.getMessage(null) ==
                ["'format' has no effect on 'day': no production in the winning plan consumed it"]

        where:
        order                  | constructors
        'cheap one first'      | ['Event(LocalDate day) { }', 'Event(String day) { }']
        'expensive one first'  | ['Event(String day) { }', 'Event(LocalDate day) { }']
    }
}
