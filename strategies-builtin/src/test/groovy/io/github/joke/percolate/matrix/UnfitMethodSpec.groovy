package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary
import static io.github.joke.percolate.matrix.MapperRunners.map
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * A method of the mapper for the pair of a built-in conversion that does not fit because of its nullness. Percolate does
 * not replace it with the built-in conversion without a message.
 */
@Tag('integration')
class UnfitMethodSpec extends Specification {

    def 'a method for the pair that does not fit is not replaced: #method'() {
        expect:
        map(method, argument) == REFUSED

        where:
        method | argument
        'Status map(String a); default @Nullable Status parse(String s) { return null; }' | '"ACTIVE"'
        'int map(String a); default @Nullable Integer parse(String s) { return null; }' | '"5"'
        'long map(String a); default @Nullable Long parse(String s) { return null; }' | '"5"'
        'String map(java.util.UUID a); default @Nullable String text(java.util.UUID id) { return null; }' | 'java.util.UUID.randomUUID()'
        'String map(int a); default @Nullable String text(Integer value) { return null; }' | '5'
        'List<String> map(List<java.util.UUID> a); default @Nullable String text(java.util.UUID id) { return null; }' | 'List.of()'
        'java.math.BigDecimal map(int a); default java.math.@Nullable BigDecimal money(int v) { return null; }' | '5'
        'java.math.BigInteger map(Integer a); default java.math.@Nullable BigInteger huge(Integer v) { return null; }' | '5'
        'java.math.BigDecimal map(String a); default java.math.@Nullable BigDecimal money(String s) { return null; }' | '"5"'
    }

    def 'no narrower text is parsed and widened instead of the method: #method'() {
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        '@io.github.joke.percolate.Mapper',
                        "public interface M { ${method} }"))
        def errors = compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }

        expect:
        !errors.empty
        errors.every { it.contains('can be null') }

        where:
        method << ['short', 'int', 'long', 'float', 'double'].collect { type ->
            def wrapper = type == 'int' ? 'Integer' : type.capitalize()
            "${type} map(String a); default @org.jspecify.annotations.Nullable ${wrapper} p(String s) { return null; }"
        }
    }

    def 'a method of a used type that does not fit is not replaced'() {
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source(
                        'm.Texts',
                        'package m;',
                        'public class Texts {',
                        '    public @org.jspecify.annotations.Nullable String text(java.util.UUID id) { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        '@io.github.joke.percolate.Mapper(uses = Texts.class)',
                        'public interface M { String map(java.util.UUID id); }'))

        expect:
        !compilation.errors().empty
    }

    def 'the error names the nullable result of the method'() {
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface M {',
                        '    String map(java.util.UUID id);',
                        '    default @org.jspecify.annotations.Nullable String text(java.util.UUID id) { return null; }',
                        '}'))

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }.any { it.contains('can be null') }
    }

    def 'the built-in conversion stays beside #method'() {
        expect:
        map(method, argument) == expected

        where:
        method | argument | expected
        'String map(java.util.UUID a);' | 'java.util.UUID.fromString("123e4567-e89b-12d3-a456-426614174000")' | '123e4567-e89b-12d3-a456-426614174000'
        'List<String> map(List<Integer> a);' | 'List.of(5)' | '[5]'
        // Percolate writes the body of an abstract method, so it is no method of the author.
        'String map(Integer a); @Nullable String text(@Nullable Integer value);' | '5' | '5'
        // A method without the pair.
        'String map(Integer a); default @Nullable String other(Status s) { return null; }' | '5' | '5'
        'int map(String a); default @Nullable Status parse(String s) { return null; }' | '"5"' | '5'
        // A method with a narrower result is one for a different pair.
        'long map(String a); default @Nullable Integer parse(String s) { return null; }' | '"5"' | '5'
        'int map(String a); default @Nullable Short parse(String s) { return null; }' | '"5"' | '5'
        // A method that gives a value for a text is still followed by a widening.
        'long map(String a); default int parse(String s) { return 42; }' | '"5"' | '42'
        'double map(String a); default byte parse(String s) { return 42; }' | '"5"' | '42.0'
    }

    def 'a #kind method is not callable, so the built-in conversion is used'() {
        def compilation = PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public abstract class M {',
                '    public abstract String map(java.util.UUID a);',
                "    ${kind} String conv(java.util.UUID a) { return \"\"; }",
                '}'))

        expect:
        compilation.errors().empty

        where:
        kind << ['private', 'static']
    }
}
