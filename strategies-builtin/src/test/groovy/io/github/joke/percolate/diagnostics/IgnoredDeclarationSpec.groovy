package io.github.joke.percolate.diagnostics

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A mapping annotation on a method with a body has no effect, because percolate does not generate that method. It is an
 * error at the method. The annotation of a parameter has an effect there, so it stays allowed.
 */
@Tag('integration')
class IgnoredDeclarationSpec extends Specification {

    private static final String REASON =
            ': the method has a body, so its mapping annotations have no effect. Remove them, or declare the method ' +
                    'without a body'

    private static final List<String> TYPES = [
            'class Item { public Item(String name) {} public String getName() { return "n"; } }',
            'class Special extends Item { public Special(String name) { super(name); } }',
            'enum Kind { ONE }',
            'enum Other { ONE }',
    ]

    def '#annotation on a default method is an error at the method'() {
        when:
        def compilation = compile('interface TheMapper {', [
                'Special special(Special source);',
                annotation,
                "default $signature { return null; }"])

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) } == [method + REASON]
        compilation.errors()*.lineNumber == [LINE_OF_THIRD_MEMBER]

        where:
        annotation                                               | signature                 | method
        '@Map(target = "name", source = "item.name")'            | 'Item copy(Item item)'    | 'copy(test.Item)'
        '@Map(target = "name")'                                  | 'Item copy(Item item)'    | 'copy(test.Item)'
        '@Map(target = "a", constant = "") @Map(target = "b", constant = "")' | 'Item copy(Item item)' | 'copy(test.Item)'
        '@MapEnum(source = "ONE", target = "ONE")'               | 'Other other(Kind kind)'  | 'other(test.Kind)'
        '@Ignore(target = "name")'                                         | 'Item copy(Item item)'    | 'copy(test.Item)'
        '@MapSubtype(source = Special.class, target = Special.class)' | 'Item copy(Item item)' | 'copy(test.Item)'
    }

    def 'a #modifier method of an abstract class is refused too'() {
        when:
        def compilation = compile('abstract class TheMapper {', [
                'abstract Special special(Special source);',
                '@Ignore(target = "name")',
                "$modifier Item copy(Item item) { return item; }"])

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) } == ['copy(test.Item)' + REASON]

        where:
        modifier << ['public', 'protected', 'private', 'static', 'final']
    }

    def 'an inherited method with a body is refused'() {
        when:
        def compilation = compile('interface TheMapper extends Base {', ['Special special(Special source);'],
                ['interface Base { @Ignore(target = "name") default Item copy(Item item) { return item; } }'])

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) } == ['copy(test.Item)' + REASON]
    }

    def 'an annotated method that a method with a body overrides is no error'() {
        when:
        def compilation = compile('interface TheMapper extends Base {', [
                'Special special(Special source);',
                '@Override default Item copy(Item item) { return item; }'],
                ['interface Base { @Map(target = "name", source = "item.name") Item copy(Item item); }'])

        then:
        0 * _

        expect:
        compilation.status() == Compilation.Status.SUCCESS
    }

    def 'an @Ambient parameter of a method with a body is no error'() {
        when:
        def compilation = compile('interface TheMapper {', [
                'Special special(Special source);',
                'default Item copy(Item item, @Ambient String locale) { return item; }'])

        then:
        0 * _

        expect:
        compilation.status() == Compilation.Status.SUCCESS
    }

    def 'the errors of the other methods are still reported'() {
        when:
        def found = compile('interface TheMapper {', [
                '@Ignore(target = "name") default Item copy(Item item) { return item; }',
                '@Map(target = "name", source = "item.nmae") Item map(Item item);',
                '@Ignore(target = "name") default Item again(Item item) { return item; }']).errors().collect { summary(it.getMessage(null)) }

        then:
        0 * _

        expect:
        found.size() == 3
        found.contains('copy(test.Item)' + REASON)
        found.contains('again(test.Item)' + REASON)
        found.any { it.startsWith("map(test.Item): the source 'item.nmae' does not exist") }
    }

    private static final long LINE_OF_THIRD_MEMBER = 12

    private static Compilation compile(
            final String declaration, final List<String> members, final List<String> types = []) {
        def lines = [
                'package test;',
                'import io.github.joke.percolate.Ambient;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.MapEnum;',
                'import io.github.joke.percolate.MapSubtype;',
                'import io.github.joke.percolate.Mapper;',
                'import io.github.joke.percolate.Ignore;',
                '@org.jspecify.annotations.NullMarked @Mapper',
                declaration,
                *members,
                '}',
                *types,
                *TYPES]
        PercolateCompiler.compile(JavaFileObjects.forSourceLines('test.TheMapper', lines as String[]))
    }
}
