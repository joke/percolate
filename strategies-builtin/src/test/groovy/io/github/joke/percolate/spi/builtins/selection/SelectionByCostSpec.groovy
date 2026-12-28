package io.github.joke.percolate.spi.builtins.selection

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Only the cost selects a route: the mapper itself wins over a used type, then the order of {@code uses} decides. If
 * two routes are still equal, the compilation fails and the error names them.
 */
@Tag('integration')
class SelectionByCostSpec extends Specification {

    private static final String A = 'default String a(UUID id) { return "a"; }'
    private static final String B = 'default String b(UUID id) { return "b"; }'
    private static final String TEXT = 'String text(UUID id);'
    private static final String NAMED = '@Map(target = "name", source = "id") Named named(UUID id);'
    private static final String DEFAULTED =
            '@Map(target = "name", source = "id", defaultValue = "x") Named named(UUID id);'
    private static final String VIEW = '@Map(target = "item", source = "name") View view(String name);'
    private static final String OWN = 'default Item own(String text) { return new Item(text); }'
    private static final String NULLABLE = 'default @Nullable Item own(String text) { return null; }'
    private static final String TO_ID = 'default UUID id(String text) { return null; }'
    private static final String FROM_ID = 'default Item own(UUID id) { return null; }'
    private static final String HINT =
            ' have the same cost. Remove one of them, or add a method that does the whole conversion in one step'
    private static final String NAMING_HINT = ' have the same cost. Remove one of them, ' +
            'name one of the methods with using in @Map, or add a method that does the whole conversion in one step'
    private static final String BOTH = "'t.M.a(java.util.UUID)' and 't.M.b(java.util.UUID)'"

    def 'equal routes for #rule are one error that names both'() {
        when:
        Compilation compilation = compile(uses, *members)

        then:
        0 * _

        expect:
        errors(compilation) == ["ambiguous conversion to ${place}: ${routes}${hint}".toString()]

        where:
        rule                       | uses          | members              | routes
        'a return value'           | ''            | [TEXT, A, B]         | BOTH
        'the opposite declaration' | ''            | [B, A, TEXT]         | BOTH
        'a member'                 | ''            | [NAMED, A, B]        | BOTH
        'the argument of a default' | ''           | [DEFAULTED, A, B]    | BOTH
        'an element'               | ''            | ['List<String> all(Set<UUID> ids);', A, B] | BOTH
        'one used type'            | 'Twice.class' | [VIEW]               |
                "'t.Twice.one(java.lang.String)' and 't.Twice.two(java.lang.String)'"

        and:
        place << [
                'java.lang.String for the return value in text(java.util.UUID)',
                'java.lang.String for the return value in text(java.util.UUID)',
                "java.lang.String for the target 'name' in named(java.util.UUID)",
                "java.lang.String for the target 'name' in named(java.util.UUID)",
                'java.lang.String for an element of the return value in all(java.util.Set<java.util.UUID>)',
                "t.Item for the target 'item' in view(java.lang.String)",
        ]

        and:
        hint << [NAMING_HINT, NAMING_HINT, NAMING_HINT, NAMING_HINT, HINT, NAMING_HINT]
    }

    def 'the types decide between two structures: each element gets its own list'() {
        when:
        Compilation compilation = compile('', 'List<List<String>> nested(Set<UUID> ids);', A)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('.map(uUID -> (List<String>) new ArrayList<>(Collections.singletonList(')
    }

    def 'a method without a plan reports only the missing plan'() {
        when:
        Compilation compilation = compile('', '@Map(target = "name", source = "id")',
                '@Map(target = "item", source = "id")', 'Pair pair(UUID id);', A, B)

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        !errors(compilation)[0].contains('ambiguous')
    }

    def '#rule: uses = {#uses} generates #expected'() {
        when:
        Compilation compilation = compile(uses, *members)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(expected)

        where:
        rule                                        | uses                        | members
        'the mapper wins over a used type'          | 'First.class'               | [VIEW, OWN]
        'the first used type wins'                  | 'Second.class, First.class' | [VIEW]
        'a shorter used route wins'                 | 'First.class'               | [VIEW, TO_ID, FROM_ID]
        'a safe used route wins'                    | 'First.class'               | [VIEW, NULLABLE]
        'an equal used method is not the own body'  | 'First.class'               |
                ['@Map(target = "text", source = "s") Item item(String s);']
        'a getter wins over a field of another type' | '' |
                ['@Map(target = "name", source = "holder.name") Named named(Holder holder);']

        and:
        expected << [
                'new View(this.own(name))',
                'new View(this.second.second(name))',
                'new View(this.first.first(name))',
                'new View(this.first.first(name))',
                'return new Item(s);',
                'return new Named(holder.getName());',
        ]
    }

    def 'an abstract method without a body of its own does not delegate to an equal used method'() {
        when:
        Compilation compilation = compile('First.class', 'Item item(String s);')

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        compilation.errors().first().getMessage(null).contains(
                "| route: refused: no conversion from java.lang.String to t.Item: 'first(…)' of a used type has the" +
                        ' same types, and percolate does not delegate an abstract method to it')
        compilation.errors().first().getMessage(null).contains(
                '| fix: Remove one of the two methods, or add a method that converts java.lang.String, or a part of' +
                        ' it such as its element type')
    }

    private static Compilation compile(final String uses, final String... members) {
        def lines = [
                'package t;',
                'import io.github.joke.percolate.Map;',
                'import java.util.List;',
                'import java.util.Set;',
                'import java.util.UUID;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                "@NullMarked @io.github.joke.percolate.Mapper(uses = {${uses}})",
                'public interface M {',
                *members,
                '}',
                '@NullMarked class Item { public Item(String text) {} }',
                '@NullMarked class View { public View(Item item) {} }',
                '@NullMarked class Named { public Named(String name) {} }',
                '@NullMarked class Pair { public Pair(String name, Item item) {} }',
                '@NullMarked class Holder { public UUID name = new UUID(0, 0); public String getName() { return ""; } }',
                '@NullMarked class First { public Item first(String text) { return new Item(text); } }',
                '@NullMarked class Second { public Item second(String text) { return new Item(text); } }',
                '@NullMarked class Twice {',
                'public Item one(String text) { return new Item(text); }',
                'public Item two(String text) { return new Item(text); }',
                '}',
        ]
        PercolateCompiler.compile(PercolateCompiler.source('t.M', lines*.toString() as String[]))
    }

    // The framework adds an error of its own to each mapper that stays deferred.
    private static List<String> errors(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(null)) }.findAll { !it.contains('MiscError') }*.replaceFirst(/^\w+\(.*?\): /, '')
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('t.MImpl').get().getCharContent(true).toString().replaceAll(/\n\s*/, '')
    }
}
