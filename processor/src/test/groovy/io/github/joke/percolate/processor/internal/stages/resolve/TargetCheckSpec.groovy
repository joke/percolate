package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Shape
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag


import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** Each name of a declared target must exist, without a contradiction, and each property needs a supply. */
@Tag('unit')
class TargetCheckSpec extends Specification {

    ResolveCtx ctx = Mock()
    Shapes shapes = Mock()
    SourceReads reads = Mock()
    Suggestions suggestions = new Suggestions()
    CreationCheck creation = Mock()
    PropertyTypes propertyTypes = Mock()
    HiddenMembers hidden = Mock()
    TargetCheck check = new TargetCheck(shapes, reads, suggestions, creation, propertyTypes, hidden)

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

    static TargetCheck.Built target(final List<Property> properties) {
        new TargetCheck.Built(type('T'), 'T', properties)
    }

    TargetCheck.Scope scope(final Map<String, Subject> subjects = [:], final boolean rejected = false) {
        new TargetCheck.Scope(ctx, subjects, method, errors, rejected, inputs())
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
        2 * creation.wildcard(type('T')) >> Optional.empty()
        2 * shapes.of(type('T'), ctx) >>> [Optional.empty(), Optional.of(form(Shape.refused(1, 'because')))]
        1 * creation.noForm(type('T'), ctx) >> 'no way'
        0 * _

        expect:
        errors*.message == [
                'percolate cannot create ' + type('T').text()
                        + ": no way. Add a method of your own that creates it, and remove 'a'",
                'percolate cannot create ' + type('T').text() + ': because']
    }

    def 'the parts of a built target are those inside its presence'() {
        def parts = binding(members: [a: binding(bound: true)])

        when:
        check.check(scope(), parts, type('Optional'), [])

        then:
        1 * creation.peeled(type('Optional'), ctx) >> type('T')
        1 * reads.isSequence(type('T'), ctx) >> true
        0 * _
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
        1 * creation.wildcard(target) >> Optional.empty()
        1 * shapes.of(target, ctx) >> Optional.of(form(shape))
        1 * ctx.simpleName(target.type) >> 'T'
        1 * propertyTypes.typeOf({ it.ctx.is(ctx) }, optional('name'), member) { it == ['name'] } >> Optional.of(type('String'))
        0 * _

        expect:
        errors.empty
        result.members == [name: member]
        result.unset == ['age'] as Set
    }

    def 'an argument of a conversion keeps its name, an unknown member is an error, and so is a second one'() {
        def members = [:]
        def part = binding(bound: true)
        def named = target([optional('name')])

        when:
        check.member(scope(), members, [:], Goal.ARGUMENT, part, target([]), [])
        check.member(scope(), members, [:], 'name', part, named, [])
        check.member(scope(), members, [:], 'Name', part, named, ['in'])
        check.member(scope(), members, [:], 'zip', part, named, ['in'])

        then:
        2 * propertyTypes.typeOf({ it.method.is(method) }, optional('name'), part) { it.last() == 'name' } >> Optional.of(type('String'))
        1 * hidden.reason(ctx) { it != null } >> Optional.empty()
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
        def named = target([optional('name'), required('id')])

        when:
        def results = [
                check.unset(scope(), [] as Set, 'Name', named, []),
                check.unset(scope(), ['name'] as Set, 'name', named, []),
                check.unset(scope(), [] as Set, 'id', named, ['in']),
                check.unset(scope(), [] as Set, 'zip', named, [])]

        then:
        1 * hidden.reason(ctx) { it != null } >> Optional.empty()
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

        def named = target([optional('name'), optional('age')])

        when:
        def result = check.properties(scope([:], true), parts, named, [])

        then:
        1 * propertyTypes.typeOf({ it.rejected }, optional('name'), parts.members.name) { it == ['name'] } >> Optional.of(type('String'))
        0 * _

        expect:
        result.members.keySet() == ['name'] as Set
        errors.empty
    }

    def 'an empty segment is no path'() {
        def members = [:]

        when:
        check.member(scope(), members, [:], '', binding(bound: true), target([optional('name')]), ['a'])

        then:
        0 * _

        expect:
        members == [:]
        errors*.message == ["the target 'a.' is not a path. A path is names with a dot between them"]
        check.unknown(scope(), '', target([optional('name')]), [])
                == "the target '' is not a path. A path is names with a dot between them"
    }

    def 'a type without a property has no list of properties'() {
        expect:
        check.missingName('x', [], 'String', 'name.') == "the target 'name.x' does not exist: String has no property 'x'."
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

        def named = target([optional('name'), optional('age')])

        when:
        def result = check.properties(scope(), parts, named, [])

        then:
        1 * hidden.reason(ctx) { it != null } >> Optional.empty()
        0 * _

        expect:
        result.members == [:]
        result.unset == ['name'] as Set
        errors.size() == 2
        errors[0].message.startsWith("the target 'zip' does not exist")
        errors[1].message.startsWith("nothing sets 'age' of T")
    }

    def 'the question for a hidden property asks the shapes of the revealed context'() {
        ResolveCtx revealed = Mock()
        def questions = []

        when:
        check.unknown(scope(), 'name', target([]), [])
        def found = questions.first().test(revealed)

        then:
        1 * hidden.reason(ctx) { questions.add(it) } >> Optional.of('setName is not accessible')
        1 * shapes.of(type('T'), revealed) >> Optional.of(form(Shape.of(1, [optional('name')]) { null }))
        0 * _

        expect:
        found
    }

    def 'an overloaded property records the type that was selected'() {
        def property = optional('a').overloaded([type('int')])
        def members = [:]
        def selected = [:]
        def part = binding(bound: true)

        when:
        check.supply(scope(), members, selected, property, part, [])

        then:
        1 * propertyTypes.typeOf({ it.method.is(method) }, property, part) { it == ['a'] } >> Optional.of(type('int'))
        0 * _

        expect:
        members == [a: part]
        selected == [a: type('int')]
    }

    def 'a member without a selected type is not checked against one'() {
        def members = [:]
        def selected = [:]
        def part = binding(members: [x: binding(bound: true)])
        def property = optional('a').overloaded([type('int')])

        when:
        check.supply(scope(), members, selected, property, part, [])

        then:
        1 * propertyTypes.typeOf({ it.method.is(method) }, property, part) { it == ['a'] } >> Optional.empty()
        0 * _

        expect:
        members == [:]
        selected == [:]
    }

    def 'a built target gives the checked tree'() {
        def parts = binding(members: [a: binding(bound: true)])
        def checked = binding(path: ['done'])
        TargetCheck spied = Spy(constructorArgs: [shapes, reads, suggestions, creation, propertyTypes, hidden])
        def target = scope()

        when:
        def result = spied.check(target, parts, type('T'), ['p'])

        then:
        1 * creation.peeled(type('T'), ctx) >> type('T')
        1 * spied.built(target, parts, type('T'), ['p']) >> checked
        1 * spied._
        0 * _

        expect:
        result.is(checked)
    }

    def 'a part that is only unset is named by the contradiction'() {
        expect:
        check.contradiction(binding(unset: ['z']), []).contains("its part 'z' is declared too")
    }

    def 'the checked tree keeps the path and the source of the target'() {
        def parts = binding(path: ['in'], bound: true, members: [:], options: [])
        def shape = [optional('name')]

        when:
        def result = check.properties(scope([:], true), parts, target(shape), [])

        then:
        0 * _

        expect:
        result.sourcePath == ['in']
        result.bound
    }

    def 'a member below another target is named with its whole path'() {
        def members = [name: binding()]

        when:
        check.add(scope(['in.name': declared]), members, optional('name'), binding(), ['in'])
        check.member(scope(['in.zip': declared]), [:], [:], 'zip', binding(), target([]), ['in'])
        check.unset(scope(['in.zip': declared]), [] as Set, 'zip', target([]), ['in'])

        then:
        2 * hidden.reason(ctx) { it != null } >> Optional.empty()
        0 * _

        expect:
        errors*.message == [
                "duplicate target 'in.name'",
                "the target 'in.zip' does not exist: T has no property 'zip'.",
                "@Unset names 'in.zip': the target 'in.zip' does not exist: T has no property 'zip'."]
        errors*.subject.every { it.is(declared) }
    }

    def 'a property with one type records no selection, and its parts are checked against that type'() {
        def selected = [:]
        def members = [:]
        def part = binding(bound: true)
        def checked = binding(path: ['done'])
        TargetCheck spied = Spy(constructorArgs: [shapes, reads, suggestions, creation, propertyTypes, hidden])
        def target = scope()

        when:
        spied.supply(target, members, selected, optional('a'), part, ['in'])

        then:
        1 * propertyTypes.typeOf(target, optional('a'), part, ['in', 'a']) >> Optional.of(type('String'))
        1 * spied.check(target, part, type('String'), ['in', 'a']) >> checked
        1 * spied.add(target, members, optional('a'), checked, ['in']) >> {}
        1 * spied._
        0 * _

        expect:
        selected == [:]
    }

    def 'a hidden property is one only if a form has it: #reason'() {
        ResolveCtx revealed = Mock()
        def questions = []

        when:
        def text = check.unknown(scope(), 'name', target([]), ['in'])
        def found = questions.first().test(revealed)

        then:
        1 * hidden.reason(ctx) { questions.add(it) } >> Optional.of(reason)
        1 * shapes.of(type('T'), revealed) >> form.call()
        0 * _

        expect:
        !found
        text == "the target 'in.name' cannot be set: " + reason

        where:
        reason      | form
        'no form'   | { Optional.empty() }
        'no member' | { Optional.of(new Shapes.Form(null, Shape.of(1, []) { null })) }
    }
}
