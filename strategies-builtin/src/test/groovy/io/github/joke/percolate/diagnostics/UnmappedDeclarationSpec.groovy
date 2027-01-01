package io.github.joke.percolate.diagnostics

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/** Where the levels for unmapped properties can stand, and the options that select them. */
@Tag('integration')
class UnmappedDeclarationSpec extends Specification {

    def 'javac knows both options and gives no warning for them'() {
        def compilation = compile(['-Apercolate.unmapped.target=warn', '-Apercolate.unmapped.source=ignore'],
                mapper('interface Source {}', 'interface TheMapper { @Map(target = "name", source = "person.name") Item map(Person person); }'))

        expect:
        compilation.errors().empty
        compilation.warnings().empty
    }

    def 'an unknown value of #option is an error'() {
        def compilation = compile(["-A${option}=strict".toString()],
                mapper('interface Source {}', 'interface TheMapper { @Map(target = "name", source = "person.name") Item map(Person person); }'))

        expect:
        texts(compilation) == ["the option ${option} has the value 'strict'. It takes error, warn or ignore".toString()]

        where:
        option << ['percolate.unmapped.target', 'percolate.unmapped.source']
    }

    def 'two supertypes with #name fail as for a different @Map'() {
        def compilation = compile([], mapper(
                'interface First { @Map(target = "name", source = "person.name") ' + first + ' Item map(Person person); } ' +
                        'interface Second { @Map(target = "name", source = "person.name") ' + second +
                        ' Item map(Person person); }',
                'interface TheMapper extends First, Second {}'))

        expect:
        texts(compilation).findAll { it.contains('different mapping declarations') }.size() == 1

        where:
        name | first | second
        'a level and none' | '@Unmapped(source = Unmapped.Level.ERROR)' | ''
        'two levels' | '@Unmapped(source = Unmapped.Level.ERROR)' | '@Unmapped(source = Unmapped.Level.WARN)'
        'different ignored sources' | '@Ignore(source = "person.age")' | ''
    }

    def 'a declaration that only one of two supertypes has rejected is a difference: #first and #second'() {
        def compilation = compile([], mapper(
                "interface First { ${first} @Map(target = 'name', source = 'person.name') Item map(Person person); } "
                        .replace("'", '"') +
                        "interface Second { ${second} @Map(target = 'name', source = 'person.name') Item map(Person person); }"
                        .replace("'", '"'),
                'interface TheMapper extends First, Second {}'))

        expect:
        texts(compilation).findAll { it.contains('different mapping declarations') }.size() == 1

        where:
        first       | second
        '@Unmapped' | ''
        ''          | '@Unmapped'
    }

    def 'two supertypes with equal levels are one method'() {
        def declaration = '@Map(target = "name", source = "person.name") @Unmapped(source = Unmapped.Level.IGNORE) ' +
                'Item map(Person person);'
        def compilation = compile([], mapper(
                "interface First { ${declaration} } interface Second { ${declaration} }".toString(),
                'interface TheMapper extends First, Second {}'))

        expect:
        compilation.errors().empty
    }

    def 'a method with a body that has #annotation is refused'() {
        def compilation = compile([], mapper('interface Source {}',
                "interface TheMapper { ${annotation} default Item copy(Item item) { return item; } }".toString()))

        expect:
        texts(compilation).size() == 1
        texts(compilation).first().contains('the method has a body, so its mapping annotations have no effect')

        where:
        annotation << ['@Unmapped(source = Unmapped.Level.ERROR)', '@Ignore(target = "name")', '@Ignore(source = "item")']
    }

    def 'an @Unmapped without a level is an error at #place'() {
        def compilation = compile([], mapper('interface Source {}', declaration))

        expect:
        texts(compilation) == ['@Unmapped states no level. Add target = ... or source = ..., or remove it']

        where:
        place | declaration
        'a method' | 'interface TheMapper { @Unmapped @Map(target = "name", source = "person.name") Item map(Person person); }'
        'the mapper' | '@Unmapped interface TheMapper { @Map(target = "name", source = "person.name") Item map(Person person); }'
    }

    private static List<JavaFileObject> mapper(String supertypes, String declaration) {
        def header = 'package test; import io.github.joke.percolate.*; import io.github.joke.percolate.Map; '
        def named = declaration.replaceFirst('(?=interface TheMapper)', '@Mapper public ')
        [
                PercolateCompiler.source('test.Person', header + 'public record Person(String name, int age) {}'),
                PercolateCompiler.source('test.Item', header + 'public record Item(String name) {}'),
                PercolateCompiler.source('test.TheMapper', header + named + ' ' + supertypes),
        ]
    }

    private static Compilation compile(List<String> options, List<JavaFileObject> sources) {
        PercolateCompiler.compileWith(options + ['--release', '17'], sources as JavaFileObject[])
    }

    private static List<String> texts(Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }
}
