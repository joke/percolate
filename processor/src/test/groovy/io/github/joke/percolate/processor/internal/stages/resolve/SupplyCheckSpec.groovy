package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** One error names all properties without a supply, with what the author probably wants. */
@Tag('unit')
class SupplyCheckSpec extends Specification {

    ResolveCtx ctx = Mock()
    SourceReads reads = Mock()
    SupplyCheck check = new SupplyCheck(reads, new Suggestions())

    Subject method = Mock()
    Subject declared = Mock()
    List<NameError> errors = []

    static Property optional(final String name) {
        Property.optional(name, type('String'))
    }

    static Property required(final String name) {
        Property.required(name, type('String'))
    }

    static TargetCheck.Built target(final List<Property> properties) {
        new TargetCheck.Built(type('T'), 'T', properties)
    }

    static EqualNames.Result result(final Map values = [:]) {
        new EqualNames.Result([], (values.settled ?: []) as Set, values.idle ?: [], values.sources ?: [], false)
    }

    TargetCheck.Scope scope() {
        new TargetCheck.Scope(ctx, [:], method, errors, false, inputs(input('person', type('Person'))))
    }

    EqualNames.Source source(final String path) {
        new EqualNames.Source([path], [type('Person')], declared)
    }

    def 'only a property that is asked for and that no declaration names is open'() {
        expect:
        check.open([] as Set, [Property.extra('tag', type('String'))]) == []
        check.open(['a'] as Set, [optional('a'), optional('b')]) == [optional('b')]
    }

    def 'all properties without a supply are one error'() {
        def built = target([optional('a'), optional('b')])

        when:
        check.report(scope(), built, [], ['a'] as Set, result(), false)
        check.report(scope(), built, [], ['a', 'b'] as Set, result(), false)
        check.report(scope(), built, [], [] as Set, result(settled: ['a', 'b']), false)

        then:
        0 * _

        expect:
        errors*.message == ["nothing sets 'b' of T. Add @Map(target = \"b\", ...), or keep the default of the class"
                + ' with @Unset("b")']
        errors*.subject.every { it.is(method) }
    }

    def 'a mapping without an effect is a part of the error for missing properties: unknown name #unknown'() {
        def built = target([required('a')])
        def idle = new NameError(declared, 'no effect')

        when:
        check.report(scope(), built, [], [] as Set, result(idle: [idle]), unknown)

        then:
        0 * _

        expect:
        errors*.message == ['nothing sets \'a\' of T. Add @Map(target = "a", ...)' + end]

        where:
        unknown | end
        false   | '. no effect'
        true    | ''
    }

    def 'a mapping without an effect is its own error if no property is missing: unknown name #unknown'() {
        def built = target([optional('a')])
        def idle = new NameError(declared, 'no effect')

        when:
        check.report(scope(), built, [], ['a'] as Set, result(idle: [idle]), unknown)

        then:
        0 * _

        expect:
        errors*.message == expected
        errors*.subject.every { it.is(declared) }

        where:
        unknown | expected
        false   | ['no effect. Remove it']
        true    | []
    }

    def 'the error for missing properties ends with the proposals'() {
        def built = target([required('a')])
        SupplyCheck spied = Spy(constructorArgs: [reads, new Suggestions()])
        def target = scope()
        def sources = [source('person')]

        when:
        spied.report(target, built, ['in'], [] as Set, result(sources: sources), false)

        then:
        1 * spied.proposals(target, ['in'], built.properties, built.properties, sources) >> '. Hint'
        1 * spied.open([] as Set, built.properties) >> built.properties
        1 * spied.nothingSets(target, built.properties, 'T', ['in']) >> 'text'
        1 * spied._
        0 * _

        expect:
        errors*.message == ['text. Hint']
    }

    def 'the text for missing properties proposes a way for each'() {
        expect:
        check.nothingSets(scope(), [required('a')], 'T', ['x']) == "nothing sets 'x.a' of T. Add @Map(target = \"x.a\", ...)"
        check.nothingSets(scope(), [optional('a'), required('b'), optional('c')], 'T', []) == (
                "nothing sets 'a', 'b', 'c' of T. Add @Map(target = \"a\", ...) and one for each other name, or keep the"
                + ' default of the class with @Unset({"a", "c"})')
    }

    def 'a parameter with the name of a property is proposed'() {
        expect:
        check.parameter(scope(), ['in'], 'person')
                == '. The parameter \'person\' is a source only with @Map(target = "in.person", source = "person")'
        check.parameter(scope(), [], 'name') == ''
    }

    def 'a property of a source with a similar name is proposed, apart from one that the target has too'() {
        def person = source('person')

        when:
        def texts = [
                check.similar(scope(), 'username', ['name'] as Set, [person]),
                check.similar(scope(), 'username', ['userName'] as Set, [person])]

        then:
        2 * reads.properties(type('Person'), ctx) >> ['name', 'userName']
        0 * _

        expect:
        texts == [". Did you mean 'person.userName'?", '']
    }

    def 'each missing property has its proposals, and without a mapping there are none'() {
        def properties = [required('name'), required('zip')]
        def sources = [source('home')]
        SupplyCheck spied = Spy(constructorArgs: [reads, new Suggestions()])
        def target = scope()

        when:
        def texts = [
                spied.proposals(target, [], properties, properties, sources),
                spied.proposals(target, [], properties, properties, [])]

        then:
        1 * spied.parameter(target, [], 'name') >> 'a'
        1 * spied.similar(target, 'name', ['name', 'zip'] as Set, sources) >> 'b'
        1 * spied.parameter(target, [], 'zip') >> 'c'
        1 * spied.similar(target, 'zip', ['name', 'zip'] as Set, sources) >> 'd'
        2 * spied._
        0 * _

        expect:
        texts == ['abcd', '']
    }
}
