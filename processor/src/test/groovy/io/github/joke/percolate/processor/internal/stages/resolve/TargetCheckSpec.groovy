package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Shape
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.type

/** Each name of a declared target must exist, without a contradiction, and each property needs a supply. */
@Tag('unit')
class TargetCheckSpec extends Specification {

    ResolveCtx ctx = Mock()
    Shapes shapes = Mock()
    SourceReads reads = Mock()
    Suggestions suggestions = new Suggestions()
    TargetCheck check = new TargetCheck(shapes, reads, suggestions)

    Subject method = Mock()
    Subject declared = Mock()
    List<NameError> errors = []

    static Property optional(final String name) {
        Property.optional(name, type('String'))
    }

    static Property required(final String name) {
        Property.required(name, type('String'))
    }

    static Shapes.Form form(final Shape shape) {
        new Shapes.Form(null, shape)
    }

    TargetCheck.Scope scope(final Map<String, Subject> subjects = [:], final boolean rejected = false) {
        new TargetCheck.Scope(ctx, subjects, method, errors, rejected)
    }

    def 'a binding that declares no part is not checked'() {
        def bound = binding(bound: true)

        when:
        def result = check.check(scope(), bound, type('T'), [])

        then:
        0 * _

        expect:
        result.is(bound)
        errors.empty
    }

    def 'a bound target with a declared part is a contradiction'() {
        def both = binding(bound: true, unset: ['a'])

        when:
        def result = check.check(scope(), both, type('T'), [])

        then:
        0 * _

        expect:
        result.is(both)
        errors*.message == ["the return value has a source or a constant, and its part 'a' is declared too."
                + ' Remove one of them']
        check.contradiction(both, ['x', 'y'])
                == "the target 'x.y' and its part 'x.y.a' are both declared. Remove one of them"
    }

    def 'the parts of a presence target are those of its value'() {
        def optional = type('Optional', type('T'))
        Presence presence = Mock()

        when:
        def peeled = check.peeled(optional, ctx)

        then:
        1 * ctx.containerOf(optional) >> Optional.of(new ContainerView(presence, optional))
        1 * ctx.containerOf(type('T')) >> Optional.empty()
        0 * _

        expect:
        peeled == type('T')
    }

    def 'a path cannot go into a sequence'() {
        def parts = binding(members: [a: binding(bound: true)])
        def target = scope()

        when:
        def result = check.built(target, parts, type('List'), ['items'])

        then:
        1 * reads.isSequence(type('List'), ctx) >> true
        0 * _

        expect:
        result.is(parts)
        target.sequences == ['items'] as Set
        errors*.message == ["the target 'items.a' is a property of one element of " + type('List').text()
                + ', and a path cannot go into a sequence. Declare this @Map on a method that creates one element']
    }

    def 'a type without a form, or with a refused one, cannot be created'() {
        def parts = binding(members: [a: binding(bound: true)])

        when:
        check.built(scope(), parts, type('T'), [])
        check.built(scope(), parts, type('T'), [])

        then:
        2 * reads.isSequence(type('T'), ctx) >> false
        2 * shapes.of(type('T'), ctx) >>> [Optional.empty(), Optional.of(form(Shape.refused(1, 'because')))]
        0 * _

        expect:
        errors*.message == [
                'percolate cannot create ' + type('T').text() + ': it has no builder, it is no record, and it has no'
                        + " accessible constructor. Add a method of your own that creates it, and remove 'a'",
                'percolate cannot create ' + type('T').text() + ': because']
    }

    def 'the tree gets the names of the shape'() {
        def target = type('T')
        def member = binding(bound: true)
        def parts = binding(members: [Name: member], unset: ['age'])
        def shape = Shape.of(1, [optional('name'), optional('age')]) { null }

        when:
        def result = check.built(scope(), parts, target, [])

        then:
        1 * reads.isSequence(target, ctx) >> false
        1 * shapes.of(target, ctx) >> Optional.of(form(shape))
        1 * ctx.simpleName(target.type) >> 'T'
        0 * _

        expect:
        errors.empty
        result.members == [name: member]
        result.unset == ['age'] as Set
    }

    def 'an argument of a conversion keeps its name, an unknown member is an error, and so is a second one'() {
        def members = [:]
        def part = binding(bound: true)

        when:
        check.member(scope(), members, Goal.ARGUMENT, part, [], 'T', [])
        check.member(scope(), members, 'name', part, [optional('name')], 'T', [])
        check.member(scope(), members, 'Name', part, [optional('name')], 'T', ['in'])
        check.member(scope(), members, 'zip', part, [optional('name')], 'T', ['in'])

        then:
        0 * _

        expect:
        members.keySet() == [Goal.ARGUMENT, 'name'] as Set
        errors*.message == [
                "duplicate target 'in.name'",
                "the target 'in.zip' does not exist: T has no property 'zip'. T has the properties name."]
    }

    def 'a property is matched by its name, or without the case of the first letter'() {
        def properties = [optional('name'), optional('Name')]

        expect:
        check.match('Name', properties).get().name == 'Name'
        check.match('name', properties).get().name == 'name'
        check.match('URL', [optional('uRL')]).get().name == 'uRL'
        check.match('nam', properties).empty
        check.capitalized('') == ''
        check.capitalized('ab') == 'Ab'
    }

    def 'an unset name must be a property that can be left out and has no supply'() {
        def properties = [optional('name'), required('id')]

        when:
        def results = [
                check.unset(scope(), [] as Set, 'Name', properties, 'T', []),
                check.unset(scope(), ['name'] as Set, 'name', properties, 'T', []),
                check.unset(scope(), [] as Set, 'id', properties, 'T', ['in']),
                check.unset(scope(), [] as Set, 'zip', properties, 'T', [])]

        then:
        0 * _

        expect:
        results == [Optional.of('name'), Optional.empty(), Optional.empty(), Optional.empty()]
        errors*.message == [
                "@Unset names 'name', which has a @Map too. Remove one of them",
                "@Unset names 'in.id', and T cannot be created without it. Add @Map(target = \"in.id\", ...) and remove"
                        + ' it from @Unset',
                "@Unset names 'zip': the target 'zip' does not exist: T has no property 'zip'. T has the properties"
                        + ' name, id.']
    }

    def 'a wrong name stands for the property that it looks like'() {
        expect:
        check.named(['Name', 'agee', 'zzzzz'].stream(), [optional('name'), optional('age')]) == ['name', 'age'] as Set
    }

    def 'all properties without a supply are one error'() {
        when:
        check.missing(scope(), ['a'] as Set, [optional('a'), optional('b')], 'T', [])
        check.missing(scope(), ['a', 'b'] as Set, [optional('a'), optional('b')], 'T', [])

        then:
        0 * _

        expect:
        errors*.message == ["nothing sets 'b' of T. Add @Map(target = \"b\", ...), or keep the default of the class"
                + ' with @Unset("b")']
    }

    def 'nothing asks for a supply of an extra property'() {
        when:
        check.missing(scope(), [] as Set, [Property.extra('tag', type('String'))], 'T', [])

        then:
        0 * _

        expect:
        errors.empty
    }

    def 'the text for missing properties proposes a way for each'() {
        expect:
        check.nothingSets([required('a')], 'T', ['x']) == "nothing sets 'x.a' of T. Add @Map(target = \"x.a\", ...)"
        check.nothingSets([optional('a'), required('b'), optional('c')], 'T', []) == (
                "nothing sets 'a', 'b', 'c' of T. Add @Map(target = \"a\", ...) and one for each other name, or keep the"
                + ' default of the class with @Unset({"a", "c"})')
    }

    def 'a target below a sequence belongs to an element'() {
        def target = scope()
        target.sequences.add(sequence)

        expect:
        target.isInSequence(path) == inside

        where:
        sequence | path           | inside
        ''       | ['a']          | true
        'items'  | ['items', 'a'] | true
        'items'  | ['items']      | false
        'items'  | ['itemsCount'] | false
    }

    def 'a rejected declaration is missing from the tree, so nothing is said about a missing supply'() {
        def parts = binding(members: [name: binding(bound: true)])

        when:
        def result = check.properties(scope([:], true), parts, [optional('name'), optional('age')], 'T', [])

        then:
        0 * _

        expect:
        result.members.keySet() == ['name'] as Set
        errors.empty
    }

    def 'an empty segment is no path'() {
        def members = [:]

        when:
        check.member(scope(), members, '', binding(bound: true), [optional('name')], 'T', ['a'])

        then:
        0 * _

        expect:
        members == [:]
        errors*.message == ["the target 'a.' is not a path. A path is names with a dot between them"]
        check.unknown('', [optional('name')], 'T', [])
                == "the target '' is not a path. A path is names with a dot between them"
    }

    def 'a type without a property has no list of properties'() {
        expect:
        check.unknown('x', [], 'String', ['name']) == "the target 'name.x' does not exist: String has no property 'x'."
    }

    def 'an error stands at the declaration at or below its path, else at the method'() {
        def subject = scope(['a.b': declared])

        expect:
        subject.subjectOf('a.b').is(declared)
        subject.subjectOf('a').is(declared)
        subject.subjectOf('c').is(method)
        subject.subjectOf('').is(method)
    }

    def 'the properties of a shape are checked together'() {
        def parts = binding(members: [zip: binding(bound: true)], unset: ['name'])

        when:
        def result = check.properties(scope(), parts, [optional('name'), optional('age')], 'T', [])

        then:
        0 * _

        expect:
        result.members == [:]
        result.unset == ['name'] as Set
        errors.size() == 2
        errors[0].message.startsWith("the target 'zip' does not exist")
        errors[1].message.startsWith("nothing sets 'age' of T")
    }
}
