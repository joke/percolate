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

    def 'a strategy whose #text throws, which is asked for after the search, is named'() {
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
                'map(java.lang.String): the extension io.github.joke.percolate.spi.builtins.failing.LateFailureFixtureStrategy ' +
                        "failed: java.lang.IllegalStateException: broken $text" as String,
        ]

        where:
        text      | type
        'reason'  | 'Buzz'
        'warning' | 'Hiss'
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
        'text form match' | 'Unmatchable' | 'Unmatchable' | 'Unmatchable map(String value);'                     | 'map(java.lang.String)'                        | 'FailingFixtureTextForm' | 'broken match'
    }

    def 'a null pointer in a conversion names the conversion and the method'() {
        when:
        def compilation = PercolateCompiler.compile(
                JavaFileObjects.forSourceString('examples.failing.Nil', """
                        package examples.failing;
                        public final class Nil {}
                        """),
                JavaFileObjects.forSourceString('examples.failing.M', """
                        package examples.failing;
                        import io.github.joke.percolate.Mapper;
                        @Mapper
                        public interface M {
                            Nil map(String value);
                        }
                        """))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [
                'map(java.lang.String): the extension io.github.joke.percolate.spi.builtins.failing.FailingFixtureConversion ' +
                        'failed: java.lang.NullPointerException: broken conversion',
        ]
    }

    def 'a reader that throws for a method of a used type is named'() {
        when:
        def compilation = PercolateCompiler.compile(
                JavaFileObjects.forSourceString('examples.failing.Helper', '''
                        package examples.failing;
                        public class Helper {
                            public String text(Integer explodingArgument) { return ""; }
                        }
                        '''),
                JavaFileObjects.forSourceString('examples.failing.M', '''
                        package examples.failing;
                        import io.github.joke.percolate.Mapper;
                        @Mapper(uses = Helper.class)
                        public interface M {
                            String map(Integer value);
                        }
                        '''))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [
                'text(java.lang.Integer): the extension io.github.joke.percolate.spi.builtins.failing.FailingFixtureReader ' +
                        'failed: java.lang.IllegalStateException: broken reader',
        ]
    }

    def 'a reader that throws #place is named, and the next mapper is generated'() {
        when:
        def compilation = PercolateCompiler.compile(
                JavaFileObjects.forSourceString("examples.failing.$type", """
                        package examples.failing;
                        import io.github.joke.percolate.Mapper;
                        @Mapper
                        public interface $type {
                            $method
                        }
                        """),
                JavaFileObjects.forSourceString('examples.failing.Sound', """
                        package examples.failing;
                        import io.github.joke.percolate.Mapper;
                        @Mapper
                        public interface Sound {
                            Long map(Integer value);
                        }
                        """))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [
                "${signature}the extension io.github.joke.percolate.spi.builtins.failing.FailingFixtureReader " +
                        'failed: java.lang.IllegalStateException: broken reader' as String,
        ]
        compilation.@generatedFiles*.name.any { it.endsWith('SoundImpl.java') }

        where:
        place                     | type              | method                                         | signature
        'for a method'            | 'M'               | 'String explode(Integer value);'               | 'explode(java.lang.Integer): '
        'for a method with a body' | 'M'              | 'default String explode() { return ""; }'      | 'explode(): '
        'for the type'            | 'ExplodingMapper' | 'String map(Integer value);'                   | ''
    }
}
