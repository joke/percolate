package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * A {@code constant} and a {@code defaultValue} for each type that has a form for texts.
 */
@Tag('integration')
class TextLiteralMatrixSpec extends Specification {

    private static final String STATUS = 'public enum Status { ACTIVE, CLOSED }'
    private static final String ID = '123e4567-e89b-12d3-a456-426614174000'

    def 'constant #text for #type gives #expected'() {
        expect:
        constant(type, text) == expected

        where:
        type                   | text                    | expected
        'String'               | ' x '                   | ' x '
        'int'                  | '7'                     | '7'
        'Integer'              | '7'                     | '7'
        'boolean'              | 'true'                  | 'true'
        'char'                 | 'a'                     | 'a'
        'java.math.BigInteger' | '123456789012345678901' | '123456789012345678901'
        'java.math.BigDecimal' | '1.50'                  | '1.50'
        'Status'               | 'ACTIVE'                | 'ACTIVE'
        'java.util.UUID'       | ID                      | ID
        'java.net.URI'         | 'http://example.com/a'  | 'http://example.com/a'
        'java.util.Locale'     | 'de-DE'                 | 'de_DE'
        'java.math.BigInteger' | '1.5'                   | REFUSED
        'java.math.BigDecimal' | 'abc'                   | REFUSED
        // One character is no number: a constant never goes through a char to a BigDecimal.
        'java.math.BigDecimal' | 'x'                     | REFUSED
        'java.math.BigInteger' | 'x'                     | REFUSED
        'Status'               | 'ACTIV'                 | REFUSED
        'Status'               | 'active'                | REFUSED
        'java.util.UUID'       | 'x'                     | REFUSED
        'java.net.URI'         | 'a b'                   | REFUSED
        'java.util.Locale'     | 'de_DE'                 | REFUSED
        'boolean'              | 'yes'                   | REFUSED
        'java.util.Date'       | '1'                     | REFUSED
    }

    def 'a constant is the literal of its type, also if the mapper has a method that takes a text'() {
        expect:
        run(
                '@Map(target = "v", constant = "5") T map(S a); default java.math.BigDecimal parse(String s) { return java.math.BigDecimal.TEN; }',
                'public class S { }',
                'java.math.BigDecimal',
                'new S()') == '5'
    }

    def 'defaultValue #text for #type gives #expected if the source is null'() {
        expect:
        run(
                "@Map(target = \"v\", source = \"a.v\", defaultValue = \"${text}\") T map(S a);",
                nullableSource(type),
                type,
                'new S(null)') == expected

        where:
        type                   | text                   | expected
        'Integer'              | '7'                    | '7'
        'java.math.BigInteger' | '5'                    | '5'
        'java.math.BigDecimal' | '1.50'                 | '1.50'
        'Status'               | 'CLOSED'               | 'CLOSED'
        'java.util.UUID'       | ID                     | ID
        'java.net.URI'         | 'http://example.com/a' | 'http://example.com/a'
        'java.util.Locale'     | 'de-DE'                | 'de_DE'
        'Status'               | 'ACTIV'                | REFUSED
        'java.util.Locale'     | 'de_DE'                | REFUSED
    }

    def 'a defaultValue that is no literal is refused, also if the mapper has a method that takes a text'() {
        expect:
        run(
                '@Map(target = "v", source = "a.v", defaultValue = "ACTIV") T map(S a); default Status parse(String s) { return Status.ACTIVE; }',
                nullableSource('Status'),
                'Status',
                'new S(null)') == REFUSED
    }

    def 'a default of an Optional #direction'() {
        expect:
        new MapperRunner().run(
                [
                        '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v", defaultValue = "CLOSED") T map(S a); }',
                        "public class S { final ${source} v; public S(${source} v) { this.v = v; } public ${source} getV() { return v; } }",
                        "public class T { final ${target} v; public T(${target} v) { this.v = v; } public String toString() { return String.valueOf(v); } }",
                        STATUS,
                ],
                'map',
                "new S(${argument})") == expected

        where:
        direction    | source             | target             | argument                     | expected
        'as source'  | 'Optional<Status>' | 'Status'           | 'Optional.empty()'           | 'CLOSED'
        'as target'  | 'Optional<Status>' | 'Optional<Status>' | 'Optional.empty()'           | 'Optional[CLOSED]'
        'with value' | 'Optional<Status>' | 'Optional<Status>' | 'Optional.of(Status.ACTIVE)' | 'Optional[ACTIVE]'
    }

    def 'the error for an unknown enum constant names the text and the type'() {
        when:
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source(
                        'm.TheMapper',
                        'package m;',
                        'import io.github.joke.percolate.*;',
                        '@Mapper public interface TheMapper {',
                        '    @io.github.joke.percolate.Map(target = "v", constant = "ACTIV") T map(S a);',
                        '}'),
                PercolateCompiler.source('m.S', 'package m;', 'public class S { }'),
                PercolateCompiler.source('m.Status', 'package m;', STATUS),
                PercolateCompiler.source('m.T', 'package m;', 'public class T { public T(Status v) { } }'))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }.any { it.contains("cannot coerce 'ACTIV' to Status") }
    }

    private static String constant(String type, String text) {
        run("@Map(target = \"v\", constant = \"${text}\") T map(S a);", 'public class S { }', type, 'new S()')
    }

    private static String nullableSource(String type) {
        "public class S { final ${nullable(type)} v; public S(${nullable(type)} v) { this.v = v; } public ${nullable(type)} getV() { return v; } }"
    }

    // A type annotation stands before the simple name of a qualified type.
    private static String nullable(String type) {
        def name = type.lastIndexOf('.') + 1
        "${type.substring(0, name)}@Nullable ${type.substring(name)}"
    }

    private static String run(String method, String source, String type, String argument) {
        def declarations = [
                "@Mapper public interface TheMapper { ${method} }",
                source,
                "public class T { final ${type} v; public T(${type} v) { this.v = v; } public String toString() { return String.valueOf(v); } }",
                STATUS,
        ]
        new MapperRunner().run(declarations, 'map', argument)
    }
}
