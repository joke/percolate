package io.github.joke.percolate.spi.builtins.failing

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * An exception of a strategy is a compile error that names the strategy and the method of the mapper.
 */
@Tag('integration')
class FailingStrategySpec extends Specification {

    def 'a strategy that throws in #place is named, with the method and the message'() {
        when:
        def compilation = PercolateCompiler.compile(
                JavaFileObjects.forSourceString("examples.failing.$type", """
                        package examples.failing;
                        public final class $type {}
                        """),
                JavaFileObjects.forSourceString('examples.failing.M', """
                        package examples.failing;
                        import io.github.joke.percolate.Mapper;
                        @Mapper
                        public interface M {
                            $type map(String value);
                        }
                        """))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [
                'map(java.lang.String): the strategy io.github.joke.percolate.spi.builtins.failing.FailingFixtureStrategy ' +
                        "failed: java.lang.IllegalStateException: $message" as String,
        ]

        where:
        place          | type   | message
        'its question' | 'Boom' | 'broken question'
        'its code'     | 'Fizz' | 'broken code x'
    }
}
