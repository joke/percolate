package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** One error names all properties without a supply, with what the author probably wants. */
@Tag('unit')
class SupplyCheckSpec extends Specification {

    ResolveCtx ctx = Mock()
    SourceReads reads = Mock()
    ConstructorNames constructorNames = Mock()
    SupplyCheck check = new SupplyCheck(reads, new Suggestions(), constructorNames)

    Subject method = Mock()
    Subject declared = Mock()
    List<NameError> errors = []
    List<NameError> warnings = []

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
        new EqualNames.Result([], (values.settled ?: []) as Set, values.idle ?: [], values.sources ?: [],
                values.unreadable ?: [], false)
    }

    TargetCheck.Scope scope(final UnmappedLevel level = UnmappedLevel.ERROR) {
        new TargetCheck.Scope(ctx, [:], method, errors, false, inputs(input('person', type('Person'))), level, warnings)
    }

    EqualNames.Source source(final String path) {
        new EqualNames.Source([path], [type('Person')], declared, EqualNames.Role.ONLY)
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
                + ' with @Ignore(target = "b")']
        errors*.subject.every { it.is(method) }
    }

    def 'a mapping without an effect is a part of the error for missing properties: faulty #faulty'() {
        def built = target([required('a')])
        def idle = new NameError(declared, 'no effect')

        when:
        check.report(scope(), built, [], [] as Set, result(idle: [idle]), faulty)

        then:
        1 * constructorNames.unknown(ctx, built.type, built.properties) >> Optional.empty()
        0 * _

        expect:
        errors*.message == ['nothing sets \'a\' of T. Add @Map(target = "a", ...)' + end]

        where:
        faulty | end
        false   | '. no effect'
        true    | ''
    }

    def 'a mapping without an effect is its own error if no property is missing: faulty #faulty'() {
        def built = target([optional('a')])
        def idle = new NameError(declared, 'no effect')

        when:
        check.report(scope(), built, [], ['a'] as Set, result(idle: [idle]), faulty)

        then:
        0 * _

        expect:
        errors*.message == expected
        errors*.subject.every { it.is(declared) }

        where:
        faulty | expected
        false   | ['no effect. Remove it']
        true    | []
    }

    def 'the error for missing properties ends with the proposals and the names that cannot be read'() {
        def built = target([required('a')])
        SupplyCheck spied = Spy(constructorArgs: [reads, new Suggestions(), constructorNames])
        def target = scope()
        def sources = [source('person')]
        def equal = result(sources: sources, unreadable: ['Hidden'])

        when:
        spied.report(target, built, ['in'], [] as Set, equal, false)

        then:
        1 * spied.leftOut(UnmappedLevel.ERROR, built.properties) >> { callRealMethod() }
        1 * spied.without(built.properties, []) >> { callRealMethod() }
        1 * spied.unnamed(target, built, built.properties) >> Optional.empty()
        1 * spied.refuse(target, built, ['in'], built.properties, equal, []) >> { callRealMethod() }
        1 * spied.text(target, built, ['in'], built.properties, equal, []) >> { callRealMethod() }
        1 * spied.warn(target, built, ['in'], [], equal) >> { callRealMethod() }
        1 * spied.proposals(target, ['in'], built.properties, built.properties, sources) >> ['Hint?']
        1 * spied.open([] as Set, built.properties) >> built.properties
        1 * spied.nothingSets(target, built.properties, 'T', ['in']) >> 'text'
        1 * spied.sentences { it.toList() == ['text', 'Hint?', 'Hidden'] } >> 'all'
        1 * spied._
        0 * _

        expect:
        errors*.message == ['all']
    }

    def 'at the level #level the optional properties keep their default: #expected'() {
        expect:
        check.leftOut(level, [required('a'), optional('b')])*.name == expected

        where:
        level                | expected
        UnmappedLevel.ERROR  | []
        UnmappedLevel.WARN   | ['b']
        UnmappedLevel.IGNORE | ['b']
    }

    def 'the properties that are not left out stay'() {
        def all = [required('a'), optional('b')]

        expect:
        check.without(all, [all[1]]) == [all[0]]
        check.without(all, []) == all
    }

    def 'at the level #level the report gives the names that are left out, with #errorCount errors and #warningCount warnings'() {
        def built = target([required('a'), optional('b')])

        when:
        def left = check.report(scope(level), built, [], [] as Set, result(), false)

        then:
        1 * constructorNames.unknown(ctx, built.type, built.properties) >> Optional.empty()
        0 * _

        expect:
        left == names as Set
        errors.size() == errorCount
        warnings*.message == expected
        warnings.size() == warningCount

        where:
        level                | names | errorCount | warningCount | expected
        UnmappedLevel.ERROR  | []    | 1          | 0            | []
        UnmappedLevel.WARN   | ['b'] | 1          | 1            | ['nothing sets \'b\' of T. Add @Map(target = "b", ...), or keep the'
                + ' default of the class with @Ignore(target = "b")']
        UnmappedLevel.IGNORE | ['b'] | 1          | 0            | []
    }

    def 'a mapping without an effect stays an error beside a property that is left out'() {
        def built = target([optional('a')])
        def idle = new NameError(declared, 'no effect')

        when:
        def left = check.report(scope(UnmappedLevel.IGNORE), built, [], [] as Set, result(idle: [idle]), false)

        then:
        0 * _

        expect:
        left == ['a'] as Set
        errors*.message == ['no effect. Remove it']
        warnings == []
    }

    def 'each sentence stands one time, and a question keeps its mark'() {
        expect:
        check.sentences(Stream.of('a', 'b?', 'b?', 'c', 'a', 'd')) == 'a. b? c. d'
        check.sentences(Stream.empty()) == ''
    }

    def 'the text for missing properties proposes a way for each'() {
        expect:
        check.nothingSets(scope(), [required('a')], 'T', ['x']) == "nothing sets 'x.a' of T. Add @Map(target = \"x.a\", ...)"
        check.nothingSets(scope(), [optional('a'), required('b'), optional('c')], 'T', []) == (
                "nothing sets 'a', 'b', 'c' of T. Add @Map(target = \"a\", ...) and one for each other name, or keep the"
                + ' default of the class with @Ignore(target = {"a", "c"})')
    }

    def 'a parameter with the name of a property is proposed'() {
        expect:
        check.parameter(scope(), ['in'], 'person') == Optional.of(
                'The parameter \'person\' is a source only with @Map(target = "in.person", source = "person")')
        check.parameter(scope(), [], 'name') == Optional.empty()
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
        texts == [Optional.of("Did you mean 'person.userName'?"), Optional.empty()]
    }

    def 'each missing property has its proposals, and without a mapping there are none'() {
        def properties = [required('name'), required('zip')]
        def sources = [source('home')]
        SupplyCheck spied = Spy(constructorArgs: [reads, new Suggestions(), constructorNames])
        def target = scope()

        when:
        def texts = [
                spied.proposals(target, [], properties, properties, sources),
                spied.proposals(target, [], properties, properties, [])]

        then:
        1 * spied.parameter(target, [], 'name') >> Optional.of('a')
        1 * spied.similar(target, 'name', ['name', 'zip'] as Set, sources) >> Optional.of('b')
        1 * spied.parameter(target, [], 'zip') >> Optional.empty()
        1 * spied.similar(target, 'zip', ['name', 'zip'] as Set, sources) >> Optional.of('d')
        2 * spied._
        0 * _

        expect:
        texts == [['a', 'b', 'd'], []]
    }

    def 'a mandatory property without a supply is one error about a constructor without names'() {
        def built = new TargetCheck.Built(type('T'), 'T', [Property.required('arg0', type('String'))])

        when:
        def left = check.report(scope(), built, [], [] as Set, result(), false)

        then:
        1 * constructorNames.unknown(ctx, built.type, built.properties) >> Optional.of('no names')
        0 * _

        expect:
        left == [] as Set
        errors*.message == ['no names']
    }
}
