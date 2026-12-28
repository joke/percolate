package io.github.joke.percolate.spi.builtins.selection

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * An option counts only if the generated code uses it. A method of the mapper converts the date to the text, so the
 * format that only the built-in conversion uses has no effect.
 */
@Tag('integration')
class RejectedRouteOptionSpec extends Specification {

    def 'a format that only the rejected conversion uses has no effect'() {
        def mapper = JavaFileObjects.forSourceLines('test.EventMapper', '''
            package test;
            import io.github.joke.percolate.Map;
            import io.github.joke.percolate.Mapper;
            import java.time.LocalDate;
            import org.jspecify.annotations.NullMarked;
            @NullMarked @Mapper
            interface EventMapper {
                @Map(target = "day", source = "day", format = "yyyy")
                Event map(LocalDate day);
                default String text(LocalDate day) { return day.toString(); }
            }
            class Event { Event(String day) { } }
            ''')

        when:
        def compilation = PercolateCompiler.compile(mapper)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) } ==
                ["map(java.time.LocalDate): 'format' has no effect on 'day'. Remove it"]
    }
}
