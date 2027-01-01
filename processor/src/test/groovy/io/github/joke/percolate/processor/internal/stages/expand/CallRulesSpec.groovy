package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.processor.internal.graph.Input
import io.github.joke.percolate.processor.internal.graph.MethodInputs
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.method.ThisReceiver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement

import static io.github.joke.percolate.processor.test.FakeElements.defaultMethod
import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Which calls a goal cannot use.
 */
@Tag('unit')
class CallRulesSpec extends Specification {

    ResolveCtx ctx = Mock()
    @Subject
    ParameterNames names = Mock()
    CallRules rules = new CallRules(ctx, names)

    ExecutableElement generated = method('map', type('B').type, param('a', type('A').type))
    ResolvedMethod caller = resolved(generated)

    def 'a call of the generated method on its whole source never ends'() {
        def goal = key(source: type('A'), target: type('B'), caller: caller)
        def refused = rule('map', 1, Premise.from(type('A'))).calling(call(generated))

        when:
        def refusal = rules.refusalOf(goal, refused)

        then:
        0 * _

        expect:
        refusal.get().fallback
    }

    def 'a goal below a source part has no caller, so each call is permitted'() {
        def goal = key(source: type('A'), target: type('B'))
        def refused = rule('map', 1, Premise.from(type('A'))).calling(call(generated))

        when:
        def refusal = rules.refusalOf(goal, refused)

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'a different method repeats the caller if percolate does not write its own body for it: #kind'() {
        def candidate = call(other, receiver)
        CallRules spied = Spy(constructorArgs: [ctx, names])

        when:
        def repeats = spied.repeats(candidate, caller)

        then:
        1 * spied.isDelegated(candidate) >> { callRealMethod() }
        1 * spied.isUsed(candidate) >> used
        (used ? 0 : 1) * spied.isAbstract(candidate) >> isAbstract
        checks * spied.hasSameTypes(candidate.method, caller) >> sameTypes
        1 * spied._
        0 * _

        expect:
        repeats == expected

        where:
        kind                              | used  | isAbstract | sameTypes | checks | expected
        'a used method with its types'    | true  | false      | true      | 1      | true
        'an abstract method of its types' | false | true       | true      | 1      | true
        'an abstract method'              | false | true       | false     | 1      | false
        'a default method'                | false | false      | true      | 0      | false
        other = method('other', type('B').type, param('a', type('A').type))
        receiver = ThisReceiver.INSTANCE
    }

    def 'percolate writes the body of an abstract method of the mapper only: #kind'() {
        def candidate = call(subject, receiver)

        expect:
        rules.isAbstract(candidate) == isAbstract
        rules.isGenerated(candidate) == isGenerated

        where:
        kind              | subject                                                              | receiver                        | isAbstract | isGenerated
        'abstract'        | method('a', type('B').type, param('a', type('A').type))              | ThisReceiver.INSTANCE           | true       | true
        'default'         | defaultMethod('a', type('B').type, param('a', type('A').type))       | ThisReceiver.INSTANCE           | false      | false
        'a used abstract' | method('a', type('B').type, param('a', type('A').type))              | new FieldReceiver('field', 0)   | true       | false
    }

    def 'the refusal of an endless call speaks only if the call reads the source of the goal'() {
        def candidate = call(generated)
        def source = type('A')
        def refusal = rules.endless(key(source: source), candidate, source, caller)

        when:
        def text = refusal.reason.apply(null)

        then:
        1 * ctx.isAssignableType(source, source) >> reads
        0 * _

        expect:
        text.present == reads

        where:
        reads << [true, false]
    }

    def 'the message names the method of the mapper or the used type'() {
        def mine = rules.message(call(generated), type('A'), caller)
        def used = rules.message(call(generated, new FieldReceiver('field', 0)), type('A'), caller)

        expect:
        mine == 'no conversion from A to B'
        rules.correction(call(generated), type('A')) ==
                'Add a method that converts A, or a part of it such as its element type'
        rules.correction(call(generated, new FieldReceiver('field', 0)), type('A')) ==
                'Remove one of the two methods, or add a method that converts A, or a part of it such as its element type'
        rules.resultCorrection(type('A')) == 'Name a part of the source, or add a method with a body that converts A'
        used.contains("'map(…)' of a used type has the same types, and percolate does not delegate an abstract method")
    }

    def 'the argument of a call is its first parameter that is no ambient value'() {
        def subject = rule(
                'm', 1, Premise.named('zone', type('Z'), 'zone'), Premise.from('a', type('A')), Premise.from('b', type('B')))

        expect:
        rules.argument(subject) == Optional.of(type('A'))
        rules.argument(rule('n')).empty
    }

    def 'a method has the same types if the nullness of each type is equal too: #kind'() {
        def other = resolved(method('other', type('B').type, param('a', type('A').type)))

        when:
        def same = rules.hasSameTypes(caller, other)

        then:
        1 * ctx.typeUse(caller.returnType, caller.method) >> type('B')
        1 * ctx.typeUse(caller.parameterTypes[0], caller.method.parameters[0]) >> type('A')
        1 * ctx.typeUse(other.returnType, other.method) >> type('B')
        1 * ctx.typeUse(other.parameterTypes[0], other.method.parameters[0]) >> parameter
        0 * _

        expect:
        same == expected

        where:
        kind                  | parameter     | expected
        'equal types'         | type('A')     | true
        'a nullable parameter' | nullable('A') | false
    }

    def 'a published ambient value of an assignable type satisfies the premise'() {
        def goal = key(inputs: inputs(input('zone', type('Zone'), true)))
        def premise = Premise.named('p', type('Zone'), 'zone')

        when:
        def refusal = rules.missingInput(goal, rule('m', 1, premise), premise)

        then:
        1 * ctx.isAssignable(type('Zone'), type('Zone')) >> true
        0 * _

        expect:
        refusal.empty
    }

    def 'a missing or unfit ambient value is refused with a reason'() {
        def premise = Premise.named('p', type('Zone'), 'zone')
        def goal = key(inputs: inputs(published as Input[]))

        when:
        def refusal = rules.missingInput(goal, rule('m', 1, premise), premise).get()

        then:
        published.size() * ctx.isAssignable(published[0]?.type, type('Zone')) >> false
        0 * _

        expect:
        refusal.reason.apply(null).get() == text
        refusal.subject == Subjects.none()

        where:
        published                                       | text
        []                                              | "the parameter 'p' of the method needs the ambient value 'zone', which no enclosing method supplies"
        [input('zone', type('Other'), true)]            | "the parameter 'p' of the method needs the ambient value 'zone' of type Other, not assignable to declared type Zone"
        [input('zone', nullable('Zone'), true)]         | "the parameter 'p' of the method needs the ambient value 'zone' of type @Nullable Zone, not assignable to declared type Zone, because the value can be null"
    }

    def 'the refusal points at the called method of the mapper, and names a used one as required by it'() {
        def mine = rule('label').calling(call(generated))
        def used = rule('label').calling(call(generated, new FieldReceiver('field', 0)))

        expect:
        rules.subjectOf(mine) != Subjects.none()
        rules.subjectOf(used) == Subjects.none()
        rules.subjectOf(rule('label')) == Subjects.none()
        rules.suffix(used) == ' (required by label)'
        rules.suffix(mine) == ''
        rules.suffix(rule('label')) == ''
    }
    def 'the refusal of a call on what a named method returns says why percolate does not call it'() {
        def candidate = call(generated)
        def source = type('A')
        def goal = key(source: source).toBuilder().returnedBy(Optional.of('conv')).build()

        when:
        def text = rules.endless(goal, candidate, source, caller).reason.apply(null)

        then:
        1 * ctx.isAssignableType(source, source) >> true
        0 * _

        expect:
        text == Optional.of('no conversion from A to B: percolate does not call \'map(…)\' again on the result of' +
                ' using = "conv", because \'conv\' takes the complete source and can return it, so that the calls' +
                ' would never end')
    }


    def 'a key of the called method that is a name of it needs the names: #known'() {
        def premise = Premise.named('arg0', type('Zone'), 'arg0')
        def called = rule('m', 1, premise).calling(call(generated))

        when:
        def text = rules.unnamedKey(called, premise, Optional.empty())

        then:
        1 * names.unknown(generated) >> known
        0 * _

        expect:
        text == known

        where:
        known << [Optional.empty(), Optional.of('no names')]
    }

    def 'a written key of the called method does not need its names'() {
        def premise = Premise.named('p', type('Zone'), 'zone')

        when:
        def text = rules.unnamedKey(rule('m', 1, premise).calling(call(generated)), premise, Optional.empty())

        then:
        0 * _

        expect:
        text.empty
    }

    def 'a value whose key is unknown is refused, also if it has the key and the type'() {
        def premise = Premise.named('p', type('Zone'), 'arg1')
        def value = input('arg1', type('Zone'), true).withUnnamed(Optional.of('no names'))
        def goal = key(inputs: new MethodInputs([value]))

        when:
        def refusal = rules.missingInput(goal, rule('m', 1, premise), premise).get()

        then:
        0 * _

        expect:
        refusal.reason.apply(null).get() == 'no names, or write the key in @Ambient("…")'
    }

    def 'the refusal for unknown names stands at the called method of the mapper'() {
        CallRules spied = Spy(constructorArgs: [ctx, names])
        def premise = Premise.named('arg0', type('Zone'), 'arg0')
        def called = rule('m', 1, premise)
        io.github.joke.percolate.spi.Subject place = Stub()

        when:
        def refusal = spied.missingInput(key(), called, premise).get()

        then:
        1 * spied.unnamedKey(called, premise, Optional.empty()) >> Optional.of('no names')
        1 * spied.subjectOf(called) >> place
        1 * spied.suffix(called) >> ''
        1 * spied._
        0 * _

        expect:
        refusal.subject.is(place)
    }

    def 'a value whose key is written has a known key, also in a method with unknown names'() {
        def premise = Premise.named('p', type('Zone'), 'zone')
        def value = new Input('arg1', 'zone', type('Zone'), true, Optional.of('no names'))

        when:
        def text = rules.unnamedKey(rule('m', 1, premise), premise, Optional.of(value))

        then:
        0 * _

        expect:
        text.empty
    }
}
