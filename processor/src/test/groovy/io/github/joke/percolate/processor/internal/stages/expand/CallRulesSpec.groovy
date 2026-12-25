package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.Input
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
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
    CallRules rules = new CallRules(ctx)

    ExecutableElement generated = method('map', type('B').type, param('a', type('A').type))
    ResolvedMethod caller = resolved(generated)

    def 'a call of the generated method on its whole source never ends'() {
        def goal = key(source: type('A'), target: type('B'), caller: caller)
        def candidate = call(generated)
        def refused = rule('map', 1, Premise.from(type('A'))).calling(candidate)

        when:
        def refusal = rules.refusalOf(goal, refused)

        then:
        1 * ctx.isSameType(caller.returnType, caller.returnType) >> true
        1 * ctx.isSameType(caller.parameterTypes[0], caller.parameterTypes[0]) >> true
        0 * _

        expect:
        refusal.get().fallback
    }

    def 'a default method, a goal below a source part and a call with other types are permitted'() {
        def goal = key(source: type('A'), target: type('B'), caller: below)
        def refused = rule('map', 1, Premise.from(type('A'))).calling(call(called))

        when:
        def refusal = rules.refusalOf(goal, refused)

        then:
        same * ctx.isSameType({ it.toString() == 'B' }, { it.toString() == 'C' }) >> false
        0 * _

        expect:
        refusal.empty

        where:
        called                                                                     | below                                                                              | same
        defaultMethod('map', type('B').type, param('a', type('A').type))            | resolved(method('map', type('B').type, param('a', type('A').type)))                  | 0
        method('map', type('B').type, param('a', type('A').type))                   | null                                                                               | 0
        method('map', type('B').type, param('a', type('A').type))                 | resolved(method('map', type('C').type, param('a', type('A').type)))                  | 1
    }

    def 'an element that is passed as it is needs no new call of the method'() {
        def goal = key(source: type('A'), target: type('B'), caller: caller, element: true)
        def refused = rule('map', 1, Premise.from(type('A'))).calling(call(generated))

        when:
        def refusal = rules.refusalOf(goal, refused)

        then:
        1 * ctx.isSameType(caller.returnType, caller.returnType) >> true
        1 * ctx.isSameType(caller.parameterTypes[0], caller.parameterTypes[0]) >> true
        1 * ctx.fits(type('A'), type('A')) >> true
        0 * _

        expect:
        refusal.empty
    }

    def 'the refusal of an endless call speaks only if the call reads the source of the goal'() {
        def candidate = call(generated)
        def source = type('A')
        def refusal = rules.endless(key(source: source), candidate, source, caller)

        when:
        def text = refusal.text.apply(null)

        then:
        1 * ctx.isAssignable(source.type, source.type) >> reads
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
        mine == ("no conversion from A to B: 'map(…)' would call the generated method again on its whole source and"
                + " never end. Add a method that converts A, or a part of it such as its element type")
        used.contains("'map(…)' of a used type has the same types, and percolate does not delegate an abstract method")
    }

    def 'the argument of a call is its first parameter that is no ambient value'() {
        def subject = rule(
                'm', 1, Premise.named('zone', type('Z'), 'zone'), Premise.from(type('A')), Premise.from(type('B')))

        expect:
        rules.argument(subject) == Optional.of(type('A'))
        rules.argument(rule('n')).empty
    }

    def 'a method has the same types only with equal parameter types'() {
        def two = resolved(method('map', type('B').type, param('a', type('A').type), param('c', type('C').type)))

        when:
        def same = rules.hasSameTypes(caller, two)

        then:
        0 * _

        expect:
        !same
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
        refusal.text.apply(null).get() == text
        refusal.subject == Subjects.none()

        where:
        published                                       || text
        []                                              || "port 'p' names scope input 'zone', which no enclosing scope publishes"
        [input('zone', type('Other'), true)]            || "port 'p' names scope input 'zone' of type Other, not assignable to declared type Zone"
        [input('zone', nullable('Zone'), true)]         || "port 'p' names scope input 'zone' of type @Nullable Zone, not assignable to declared type Zone, because the value can be null"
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
}
