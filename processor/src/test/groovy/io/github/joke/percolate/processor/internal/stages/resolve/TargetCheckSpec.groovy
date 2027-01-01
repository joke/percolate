package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.construction.Shape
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
    EqualNames equalNames = Mock()
    SupplyCheck supplies = Mock()
    ConstructorNames constructorNames = Mock()
    TargetCheck check = new TargetCheck(
            shapes, reads, suggestions, creation, propertyTypes, hidden, equalNames, supplies, constructorNames,
            new SequenceTexts(), new TargetNames())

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

    static EqualNames.Result nothing(final Map values = [:]) {
        new EqualNames.Result(values.supplied ?: [], (values.settled ?: []) as Set, values.idle ?: [],
                values.sources ?: [], [], values.broken ?: false)
    }

    TargetCheck.Scope scope(final Map<String, Subject> subjects = [:], final boolean rejected = false) {
        new TargetCheck.Scope(ctx, subjects, method, errors, rejected, inputs(), UnmappedLevel.ERROR, [])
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
        def both = binding(bound: true, ignored: ['a'])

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
        2 * creation.wildcard(type('T'), ctx) >> Optional.empty()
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
        def parts = binding(members: [Name: member], ignored: ['age'])
        def shape = Shape.of(1, [optional('name'), optional('age')]) { null }

        when:
        def result = check.built(scope(), parts, target, [])

        then:
        1 * reads.isSequence(target, ctx) >> false
        1 * creation.wildcard(target, ctx) >> Optional.empty()
        1 * shapes.of(target, ctx) >> Optional.of(form(shape))
        1 * ctx.simpleName(target) >> 'T'
        1 * propertyTypes.typeOf({ it.ctx.is(ctx) }, optional('name'), member) { it == ['name'] } >> Optional.of(type('String'))
        1 * supplies.open(['name', 'age'] as Set, shape.properties) >> []
        1 * supplies.report({ it.errors.is(errors) }, new TargetCheck.Built(type('T'), 'T', shape.properties), [], ['name', 'age'] as Set, nothing(), false) >> ([] as Set)
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([], [], [], 'T')) >> nothing()
        0 * _

        expect:
        errors.empty
        result.members == [name: member]
        result.ignored == ['age'] as Set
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
    }

    def 'an ignored name must be a property that can be left out and has no supply'() {
        def named = target([optional('name'), required('id')])

        when:
        def results = [
                check.ignore(scope(), [] as Set, 'Name', named, []),
                check.ignore(scope(), ['name'] as Set, 'name', named, []),
                check.ignore(scope(), [] as Set, 'id', named, ['in']),
                check.ignore(scope(), [] as Set, 'zip', named, [])]

        then:
        1 * hidden.reason(ctx) { it != null } >> Optional.empty()
        0 * _

        expect:
        results == [Optional.of('name'), Optional.empty(), Optional.empty(), Optional.empty()]
        errors*.message == [
                "@Ignore names 'name', which has a @Map or a @MapAll too. Remove one of them",
                "@Ignore names 'in.id', and T cannot be created without it. Add @Map(target = \"in.id\", ...) and remove"
                        + ' it from @Ignore',
                "@Ignore names 'zip': the target 'zip' does not exist: T has no property 'zip'. T has the properties"
                        + ' name, id.']
    }

    def 'a wrong name stands for the property that it looks like'() {
        expect:
        check.named(['Name', 'agee', 'zzzzz'].stream(), [optional('name'), optional('age')]) == ['name', 'age'] as Set
    }

    def 'the open properties get the supplies of the mappings of equal names, and the tree has no fill'() {
        def fill = new Fill([], ['p'], [], declared)
        def found = new EqualNames.Supplied(optional('age'), binding(path: ['p', 'age'], bound: true))
        def parts = binding(members: [name: binding(bound: true)]).withFills([fill])
        def named = target([optional('name'), optional('age')])

        when:
        def result = check.properties(scope(), parts, named, ['in'])

        then:
        1 * propertyTypes.typeOf({ it.errors.is(errors) }, optional('name'), parts.members.name) { it == ['in', 'name'] } >> Optional.of(type('String'))
        1 * supplies.open(['name'] as Set, named.properties) >> [optional('age')]
        1 * supplies.report({ it.errors.is(errors) }, new TargetCheck.Built(type('T'), 'T', named.properties), ['in'], ['name'] as Set, nothing(supplied: [found], settled: ['age']), false) >> ([] as Set)
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([fill], [optional('age')], ['in'], 'T')) >> nothing(supplied: [found], settled: ['age'])
        1 * propertyTypes.typeOf({ it.errors.is(errors) }, optional('age'), found.binding) { it == ['in', 'age'] } >> Optional.of(type('String'))
        0 * _

        expect:
        result.members.keySet() as List == ['name', 'age']
        result.fills == []
        errors.empty
    }

    def 'an error that was there before is no wrong declaration of a part'() {
        def named = target([optional('name')])
        errors.add(new NameError(declared, 'earlier'))

        when:
        check.properties(scope(), binding(), named, [])

        then:
        1 * supplies.open([] as Set, named.properties) >> named.properties
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([], named.properties, [], 'T')) >> nothing()
        1 * supplies.report({ it.errors.is(errors) }, new TargetCheck.Built(type('T'), 'T', named.properties), [], [] as Set, nothing(), false) >> ([] as Set)
        0 * _
    }

    def 'nothing is said about missing properties if a mapping of equal names has a wrong source'() {
        def named = target([optional('name')])

        when:
        check.properties(scope(), binding(), named, [])

        then:
        1 * supplies.open([] as Set, named.properties) >> named.properties
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([], named.properties, [], 'T')) >> nothing(broken: true)
        0 * _

        expect:
        errors.empty
    }

    def 'a mapping of equal names beside a source of the same target is an error: #path'() {
        def bound = binding(bound: true).withFills([new Fill(path, ['p'], [], declared)])

        when:
        def result = check.check(scope(), bound, type('T'), path)

        then:
        0 * _

        expect:
        result.is(bound)
        errors*.message == [text + ' has a @Map and a @MapAll. Remove one of them']
        errors*.subject.every { it.is(declared) }

        where:
        path  | text
        []    | 'the return value'
        ['a'] | "the target 'a'"
    }

    def 'a target that only a mapping of equal names declares has its own texts'() {
        def filled = binding().withFills([new Fill([], ['p'], [], declared)])

        when:
        check.built(scope(), filled, type('List'), [])
        check.built(scope(), filled, type('T'), ['a'])

        then:
        1 * reads.isSequence(type('List'), ctx) >> true
        1 * reads.isSequence(type('T'), ctx) >> false
        1 * creation.wildcard(type('T'), ctx) >> Optional.empty()
        1 * shapes.of(type('T'), ctx) >> Optional.empty()
        1 * creation.noForm(type('T'), ctx) >> 'no way'
        0 * _

        expect:
        errors*.message == [
                'the return value is a ' + type('List').text() + ', and @MapAll fills the properties of one object.'
                        + ' Declare @MapAll on a method that creates one element',
                'percolate cannot create ' + type('T').text()
                        + ': no way. Add a method of your own that creates it, and remove the @MapAll']
        new SequenceTexts().filled("the target 'a.b'", type('List')).startsWith("the target 'a.b' is a ")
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
        1 * supplies.open(['name'] as Set, named.properties) >> []
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([], [], [], 'T')) >> nothing()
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
        def parts = binding(members: [zip: binding(bound: true)], ignored: ['name'])

        def named = target([optional('name'), optional('age')])

        when:
        def result = check.properties(scope(), parts, named, [])

        then:
        1 * constructorNames.unknown(ctx, type('T'), named.properties) >> Optional.empty()
        1 * hidden.reason(ctx) { it != null } >> Optional.empty()
        1 * supplies.open(['name'] as Set, named.properties) >> []
        1 * supplies.report({ it.errors.is(errors) }, new TargetCheck.Built(type('T'), 'T', named.properties), [], ['name'] as Set, nothing(), true) >> ([] as Set)
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([], [], [], 'T')) >> nothing()
        0 * _

        expect:
        result.members == [:]
        result.ignored == ['name'] as Set
        errors.size() == 1
        errors[0].message.startsWith("the target 'zip' does not exist")
    }

    def 'the properties that the level leaves out are ignored as the declared ones are'() {
        def named = target([optional('name'), optional('age')])

        when:
        def result = check.properties(scope(), binding(ignored: ['name']), named, [])

        then:
        1 * supplies.open(['name'] as Set, named.properties) >> [named.properties[1]]
        1 * supplies.report({ it.errors.is(errors) }, named, [], ['name'] as Set, nothing(), false) >> (['age'] as Set)
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([], [named.properties[1]], [], 'T')) >> nothing()
        0 * _

        expect:
        result.ignored == ['name', 'age'] as Set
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
        TargetCheck spied = Spy(constructorArgs: [shapes, reads, suggestions, creation, propertyTypes, hidden, equalNames, supplies, constructorNames, new SequenceTexts(), new TargetNames()])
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

    def 'a part that is only ignored is named by the contradiction'() {
        expect:
        check.contradiction(binding(ignored: ['z']), []).contains("its part 'z' is declared too")
    }

    def 'the checked tree keeps the path and the source of the target'() {
        def parts = binding(path: ['in'], bound: true, members: [:], options: [])
        def shape = [optional('name')]

        when:
        def result = check.properties(scope([:], true), parts, target(shape), [])

        then:
        1 * supplies.open([] as Set) { it*.name == ['name'] } >> []
        1 * equalNames.supply({ it.errors.is(errors) }, new EqualNames.Request([], [], [], 'T')) >> nothing()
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
        check.ignore(scope(['in.zip': declared]), [] as Set, 'zip', target([]), ['in'])

        then:
        2 * hidden.reason(ctx) { it != null } >> Optional.empty()
        0 * _

        expect:
        errors*.message == [
                "duplicate target 'in.name'",
                "the target 'in.zip' does not exist: T has no property 'zip'.",
                "@Ignore names 'in.zip': the target 'in.zip' does not exist: T has no property 'zip'."]
        errors*.subject.every { it.is(declared) }
    }

    def 'a property with one type records no selection, and its parts are checked against that type'() {
        def selected = [:]
        def members = [:]
        def part = binding(bound: true)
        def checked = binding(path: ['done'])
        TargetCheck spied = Spy(constructorArgs: [shapes, reads, suggestions, creation, propertyTypes, hidden, equalNames, supplies, constructorNames, new SequenceTexts(), new TargetNames()])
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

    def 'a target with a source and a mapping of equal names names the contradiction that it has: #name'() {
        Subject mapped = Mock()
        TargetCheck spied = Spy(constructorArgs: [shapes, reads, suggestions, creation, propertyTypes, hidden, equalNames, supplies, constructorNames, new SequenceTexts(), new TargetNames()])
        def target = scope()
        def bound = binding(members: members, ignored: ignored, path: ['a'], bound: true).withFills([new Fill([], ['person'], [], mapped)])

        when:
        spied.refuseBound(target, bound, ['t'])

        then:
        count * spied.contradiction(bound, ['t']) >> 'parts'
        (1 - count) * spied.described(['t']) >> 'the target'
        1 * spied._
        0 * _

        expect:
        errors*.message == [text]

        where:
        name      | members           | ignored | count | text
        'nothing' | [:]               | []      | 0     | 'the target has a @Map and a @MapAll. Remove one of them'
        'a part'  | [x: binding()]    | []      | 1     | 'parts'
        'ignored' | [:]               | ['x']   | 1     | 'parts'
    }

    def 'a name that does not exist is one error about a constructor without names'() {
        def named = target([required('arg0')])

        when:
        def result = check.properties(scope(), binding(ignored: ['first']), named, [])

        then:
        1 * constructorNames.unknown(ctx, type('T'), named.properties) >> Optional.of('no names')
        0 * _

        expect:
        result.ignored == ['first'] as Set
        errors*.message == ['no names']
    }

    def 'each declared and each ignored name has to be a property: #declared and #ignored'() {
        def parts = binding(members: declared.collectEntries { [(it): binding()] }, ignored: ignored)

        expect:
        check.exists(parts, [optional('a'), optional('b')]) == expected

        where:
        declared | ignored | expected
        []       | []      | true
        ['a']    | ['b']   | true
        ['x']    | []      | false
        ['a']    | ['x']   | false
    }

    def 'the constructor is only asked for its names if a name is no property: #ignored'() {
        def built = target([required('a')])
        TargetCheck spied = Spy(constructorArgs: [shapes, reads, suggestions, creation, propertyTypes, hidden, equalNames, supplies, constructorNames, new SequenceTexts(), new TargetNames()])
        def target = scope()
        def parts = binding(ignored: [ignored])

        when:
        def result = spied.misnamed(target, parts, built)

        then:
        1 * spied.exists(parts, built.properties) >> exists
        asked * constructorNames.unknown(ctx, type('T'), built.properties) >> Optional.of('no names')
        1 * spied._
        0 * _

        expect:
        result.present == (asked == 1)

        where:
        ignored | exists | asked
        'a'     | true   | 0
        'x'     | false  | 1
    }
}
