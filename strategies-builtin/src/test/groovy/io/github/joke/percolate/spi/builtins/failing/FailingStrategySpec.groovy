package io.github.joke.percolate.spi.builtins.failing

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * An exception of an extension is a compile error that names the extension and the method of the mapper.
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
                'map(java.lang.String): the extension io.github.joke.percolate.spi.builtins.failing.FailingFixtureStrategy ' +
                        "failed: java.lang.IllegalStateException: $message" as String,
        ]

        where:
        place          | type   | message
        'its question' | 'Boom' | 'broken question'
        'its code'     | 'Fizz' | 'broken code x'
    }

    def 'a #role that throws is named, and not the strategy that called it'() {
        when:
        def compilation = PercolateCompiler.compile(
                JavaFileObjects.forSourceString("examples.failing.$type", """
                        package examples.failing;
                        public final class $declaration {}
                        """),
                JavaFileObjects.forSourceString('examples.failing.M', """
                        package examples.failing;
                        import io.github.joke.percolate.Mapper;
                        @Mapper
                        public interface M {
                            $method
                        }
                        """))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [
                "$signature: the extension io.github.joke.percolate.spi.builtins.failing.$extension " +
                        "failed: java.lang.IllegalStateException: $message" as String,
        ]

        where:
        role            | type    | declaration | method                                                         | signature                                      | extension                | message
        'sequence'      | 'Bag'   | 'Bag<T>'    | 'Bag<String> map(java.util.List<String> value);'               | 'map(java.util.List<java.lang.String>)'        | 'FailingFixtureSequence' | 'broken sequence'
        'presence type' | 'Maybe' | 'Maybe<T>'  | 'Maybe<String> map(String value);'                             | 'map(java.lang.String)'                        | 'FailingFixturePresence' | 'broken presence'
        'text form'     | 'Label' | 'Label'     | 'Label map(String value);'                                     | 'map(java.lang.String)'                        | 'FailingFixtureTextForm' | 'broken form'
    }
}
