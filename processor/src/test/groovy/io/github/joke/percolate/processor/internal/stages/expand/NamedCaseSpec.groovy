package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.internal.stages.Specificity
import io.github.joke.percolate.processor.internal.stages.resolve.SourcePathCheck
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ThisReceiver
import java.util.function.BiPredicate
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types
import java.util.function.Consumer

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/** Which methods of the named name a goal can call. The types select, and cost never does. */
@Tag('unit')
class NamedCaseSpec extends Specification {

    ResolveCtx ctx = Mock()
    CallRules callRules = Mock()
    Offers picker = Mock()
    TypeShapes shapes = Mock()
    SourcePathCheck sourcePaths = Mock()
    Consumer<Refusal> refusals = Mock()
    Specificity specificity = Mock()
    Arguments arguments = Mock()
    Types types = Mock()
    @Subject
    NamedCase named = Spy(constructorArgs: [ctx, callRules, picker, shapes, sourcePaths, specificity, arguments])

    def one = offer('A', 'R')
    def two = offer('B', 'R')
    def goal = key(source: type('S'), binding: binding().withUsing(Optional.of('conv')))

    def 'the most specific method that takes the source is called'() {
        when:
        def selected = named.select(goal, [one, two], refusals)

        then:
        1 * picker.of([one, two], Rule.Kind.CALL) >> [one, two]
        1 * named.sourceOf(goal) >> Optional.of(type('S'))
        1 * named.closest(type('S'), [one, two]) >> [one]
        1 * named.preferred([one]) >> [one]
        1 * shapes.canBeAbsent(type('S')) >> false
        1 * named.callable(goal, [one], refusals) >> [one]
        1 * named._
        0 * _

        expect:
        selected == [one]
    }

    def 'two methods that are equally close are an ambiguity'() {
        when:
        def selected = named.select(goal, [one, two], refusals)

        then:
        1 * picker.of([one, two], Rule.Kind.CALL) >> [one, two]
        1 * named.sourceOf(goal) >> Optional.of(type('S'))
        1 * named.closest(type('S'), [one, two]) >> [one, two]
        1 * named.preferred([one, two]) >> [one, two]
        1 * named.ambiguity(goal, [one, two]) >> 'two of them'
        1 * named.refuse(refusals, 'two of them', 'Give the methods different names') >> {}
        1 * named._
        0 * _

        expect:
        selected == []
    }

    def 'each method is offered if none takes the source, also for a source that can be absent'() {
        when:
        def selected = named.select(goal, [one, two], refusals)

        then:
        1 * picker.of([one, two], Rule.Kind.CALL) >> [one, two]
        1 * named.sourceOf(goal) >> Optional.of(type('S'))
        1 * named.closest(type('S'), [one, two]) >> []
        1 * named.preferred([]) >> []
        1 * named.preferred([one, two]) >> [one, two]
        1 * shapes.canBeAbsent(type('S')) >> true
        1 * named.absent(goal, [one, two], [one, two], refusals) >> [two]
        1 * named._
        0 * _

        expect:
        selected == [two]
    }

    def 'a goal without a source and without a default has each method'() {
        def unsourced = key(binding: binding().withUsing(Optional.of('conv')))

        when:
        def selected = named.select(unsourced, [one], refusals)

        then:
        1 * picker.of([one], Rule.Kind.CALL) >> [one]
        1 * named.sourceOf(unsourced) >> Optional.empty()
        1 * named.preferred([]) >> []
        1 * named.preferred([one]) >> [one]
        1 * named.callable(unsourced, [one], refusals) >> [one]
        1 * named._
        0 * _

        expect:
        selected == [one]
    }

    def 'the source of a goal is its own one'() {
        when:
        def found = named.sourceOf(goal)

        then:
        1 * named._
        0 * _

        expect:
        found == Optional.of(type('S'))
    }

    def 'with a default, the source stands below the target'() {
        def arguments = inputs()
        def defaulted = key(inputs: arguments,
                binding: binding(members: [(Goal.ARGUMENT): binding(path: ['s', 'x'])]))

        when:
        def found = named.sourceOf(defaulted)

        then:
        1 * sourcePaths.types(['s', 'x'], arguments, ctx) >> [type('X'), type('Y')]
        1 * named._
        0 * _

        expect:
        found == Optional.of(type('X'))
    }

    def 'no method is close if no tier has one'() {
        def source = nullable('S')

        when:
        def found = named.closest(source, [one])

        then:
        1 * named.value(source) >> type('V')
        5 * named.matching([one]) { it != null } >> []
        1 * named._
        0 * _

        expect:
        found == []
    }

    def 'the tiers ask for the source itself, then what takes it, then what takes its value'() {
        def source = nullable('S')
        def value = type('V')
        def asked = []
        one = offer('A', 'R')

        when:
        def found = named.closest(source, [one])

        then:
        1 * named.value(source) >> value
        5 * named.matching([one]) { it != null } >> { calls, takes ->
            takes.test(type('A'))
            asked << asked.size()
            asked.size() == 5 ? [one] : []
        }
        2 * named.isSubtype({ it in [source, value] }, type('A')) >> false
        2 * ctx.isAssignable({ it in [source, value] }, type('A')) >> false
        1 * specificity.mostSpecific([one], { it != null }, ctx) >> [one]
        1 * named._
        0 * _

        expect:
        found == [one]
    }

    def 'the first tier with a method decides: tier #tier'() {
        def source = nullable('S')
        def calls = 0

        when:
        def found = named.closest(source, [one, two])

        then:
        1 * named.value(source) >> type('V')
        tier * named.matching([one, two]) { it != null } >> { ++calls == tier ? [two] : [] }
        1 * specificity.mostSpecific([two], { it != null }, ctx) >> [two]
        1 * named._
        0 * _

        expect:
        found == [two]

        where:
        tier << [1, 2, 3, 4, 5]
    }

    def 'each tier passes what its question accepts: #accepted'() {
        def source = nullable('S')
        def value = type('V')
        def tiers = []

        when:
        named.closest(source, [one])
        def passed = tiers*.test(type('A'))

        then:
        1 * named.value(source) >> value
        5 * named.matching([one]) { it != null } >> { offers, takes ->
            tiers << takes
            []
        }
        2 * named.isSubtype({ it in [source, value] }, type('A')) >> accepted
        2 * ctx.isAssignable({ it in [source, value] }, type('A')) >> accepted
        1 * named._
        0 * _

        expect:
        passed == [false, accepted, accepted, accepted, accepted]

        where:
        accepted << [true, false]
    }

    def 'the value of a source that can be absent: #source'() {
        ContainerView view = Mock()

        when:
        def value = named.value(nullable(source))

        then:
        1 * ctx.containerOf(type(source)) >> (contained ? Optional.of(view) : Optional.empty())
        (contained ? 1 : 0) * view.presence >> presence
        (presence ? 1 : 0) * view.element() >> nullable('E')
        1 * named._
        0 * _

        expect:
        value == type(expected)

        where:
        source     | contained | presence | expected
        'S'        | false     | false    | 'S'
        'Optional' | true      | true     | 'E'
        'List'     | true      | false    | 'List'
    }

    def 'only the methods whose parameter passes the test stay'() {
        when:
        def found = named.matching([one, two]) { it == type('B') }

        then:
        1 * named.parameter(one) >> type('A')
        1 * named.parameter(two) >> type('B')
        1 * named._
        0 * _

        expect:
        found == [two]
    }

    def 'the signature of a method is that of its arguments, else the type of its mapped parameter: #byName'() {
        def parameter = type('A')

        when:
        def signature = named.signature(one)

        then:
        1 * arguments.signature(one) >> (byName ? [p: parameter.type] : [:])
        asked * named.parameter(one) >> parameter
        1 * named._
        0 * _

        expect:
        signature == [(key): parameter.type]

        where:
        byName | asked | key
        true   | 0     | 'p'
        false  | 1     | ''
    }

    def 'a method that comes first hides a method with the same parameter type'() {
        when:
        def found = named.preferred([one, two])

        then:
        1 * named.precedes(one, one) >> false
        1 * named.precedes(two, one) >> false
        1 * named.precedes(one, two) >> true
        (0..1) * named.precedes(two, two) >> false
        1 * named._
        0 * _

        expect:
        found == [one]
    }

    def 'a method precedes another one by its position, if their parameter types are equal: #first, #second, #same'() {
        def own = call(method('conv', type('R').type), receiverAt(first))
        def other = call(method('conv', type('R').type), receiverAt(second))
        def signature = [('') : type('A').type]

        when:
        def precedes = named.precedes(one, two)

        then:
        1 * named.call(one) >> own
        1 * named.call(two) >> other
        asked * named.signature(one) >> signature
        asked * named.signature(two) >> signature
        asked * specificity.isSame(signature, signature, ctx) >> same
        1 * named._
        0 * _

        expect:
        precedes == expected

        where:
        first | second | same  | asked | expected
        0     | 1      | true  | 1     | true
        0     | 1      | false | 1     | false
        1     | 1      | true  | 0     | false
        2     | 1      | true  | 0     | false
    }

    def 'the call of an offer is the one of its rule'() {
        def candidate = call(method('conv', type('R').type))
        def offered = new Structure.Offer(Specification, rule('A', 'R').calling(candidate))

        expect:
        named.call(offered) == candidate
    }

    def 'the parameter of an offer is the argument of its rule'() {
        when:
        def parameter = named.parameter(one)

        then:
        1 * callRules.argument(one.rule) >> Optional.of(type('A'))
        1 * named._
        0 * _

        expect:
        parameter == type('A')
    }

    def 'a source that can be absent goes to the methods that accept this'() {
        def all = [one, two]

        when:
        def selected = named.absent(goal, [one, two], all, refusals)

        then:
        1 * named.parameter(one) >> type('A')
        1 * named.parameter(two) >> nullable('B')
        1 * named.acceptsAbsent(type('S'), type('A')) >> false
        1 * named.acceptsAbsent(type('S'), nullable('B')) >> true
        1 * named.callable(goal, [two], refusals) >> [two]
        1 * named._
        0 * _

        expect:
        selected == [two]
    }

    def 'the present value is mapped if no method accepts an absent source'() {
        def present = offer('P', 'R')
        def all = [one, present]

        when:
        def selected = named.absent(goal, [one], all, refusals)

        then:
        1 * named.parameter(one) >> type('A')
        1 * named.acceptsAbsent(type('S'), type('A')) >> false
        1 * picker.of(all, Rule.Kind.PRESENT) >> [present]
        1 * named._
        0 * _

        expect:
        selected == [present]
    }

    def 'a parameter accepts an absent source: absent #absent, taken as it is #taken, readable #readable'() {
        def source = type('S')
        def parameter = type('P')

        when:
        def accepts = named.acceptsAbsent(source, parameter)

        then:
        1 * shapes.canBeAbsent(parameter) >> absent
        askedTaken * ctx.isAssignableType(source.type, parameter.type) >> taken
        askedReadable * shapes.isReadable(source) >> readable
        1 * named._
        0 * _

        expect:
        accepts == expected

        where:
        absent | taken | readable | askedTaken | askedReadable | expected
        false  | true  | true     | 0          | 0             | false
        true   | true  | false    | 1          | 0             | true
        true   | false | true     | 1          | 1             | true
        true   | false | false    | 1          | 1             | false
    }

    def 'Java takes a value without boxing if it fits or is widened: #fits, #widened'() {
        def source = type('S')
        def parameter = type('P')

        when:
        def subtype = named.isSubtype(source, parameter)

        then:
        1 * ctx.fits(source, parameter) >> fits
        asked * named.isWidened(source.type, parameter.type) >> widened
        1 * named._
        0 * _

        expect:
        subtype == expected

        where:
        fits  | widened | asked | expected
        true  | false   | 0     | true
        false | true    | 1     | true
        false | false   | 1     | false
    }

    def 'only a primitive value is widened to a primitive one: #first, #second, #subtype'() {
        TypeMirror value = Mock()
        TypeMirror parameter = Mock()

        when:
        def widened = named.isWidened(value, parameter)

        then:
        1 * ctx.isPrimitive(value) >> first
        askedSecond * ctx.isPrimitive(parameter) >> second
        asked * ctx.types() >> types
        asked * types.isSubtype(value, parameter) >> subtype
        1 * named._
        0 * _

        expect:
        widened == expected

        where:
        first | second | subtype | askedSecond | asked | expected
        false | true   | true    | 0           | 0     | false
        true  | false  | true    | 1           | 0     | false
        true  | true   | false   | 1           | 1     | false
        true  | true   | true    | 1           | 1     | true
    }

    def 'a method that would call itself is refused'() {
        def candidate = call(method('conv', type('R').type))

        when:
        def callable = named.callable(goal, [one, two], refusals)

        then:
        2 * named.isItself(goal, one) >> true
        2 * named.isItself(goal, two) >> false
        1 * named.call(one) >> candidate
        1 * named.endless(candidate) >> 'endless'
        1 * named.refuse(refusals, 'endless', 'Give it a part of the source, or name a different method') >> {}
        1 * named._
        0 * _

        expect:
        callable == [two]
    }

    def 'a call is one of the method itself if it calls the caller of the goal: #expected'() {
        def own = method('conv', type('R').type)
        def calling = key(caller: resolved(caller ? own : method('other', type('R').type)))

        when:
        def itself = named.isItself(calling, one)

        then:
        1 * named.call(one) >> call(own)
        1 * named._
        0 * _

        expect:
        itself == expected

        where:
        caller | expected
        true   | true
        false  | false
    }

    def 'the texts name the method'() {
        def first = call(method('conv', type('R').type))

        when:
        def endless = named.endless(first)
        def ambiguity = named.ambiguity(goal, [two, one])

        then:
        1 * named.call(one) >> first
        1 * named.call(two) >> call(method('also', type('R').type))
        1 * named.names(goal, [two, one]) >> { callRealMethod() }
        2 * named._
        0 * _

        expect:
        endless == 'using = "conv" calls the method itself with its complete source, so the call never ends'
        ambiguity == 'ambiguous method: using = "conv" names \'also()\' and \'conv()\', and neither is more specific'
    }

    def 'a refusal has its text at each place'() {
        when:
        named.refuse(refusals, 'why', 'do this')

        then:
        1 * refusals.accept { Refusal refusal ->
            [refusal.reason.apply(null), refusal.correction.apply(null)] == [Optional.of('why'), Optional.of('do this')] }
        1 * named._
        0 * _
    }

    def 'a goal with named arguments is selected by name'() {
        def byName = key(binding: binding(bound: true).withUsing(Optional.of('conv')))

        when:
        def selected = named.select(byName, [one, two], refusals)

        then:
        1 * picker.of([one, two], Rule.Kind.CALL) >> [one, two]
        1 * named.byName(byName, [one, two], refusals) >> [two]
        1 * named._
        0 * _

        expect:
        selected == [two]
    }

    def 'without a candidate each call is offered, so that the search says why'() {
        when:
        def selected = named.byName(goal, [one, two], refusals)

        then:
        1 * arguments.candidates(goal, [one, two]) >> []
        1 * named._
        0 * _

        expect:
        selected == [one, two]
    }

    def 'candidates with different parameters are an ambiguity, else the closest one is selected: #mixed'() {
        when:
        def selected = named.byName(goal, [one, two], refusals)

        then:
        1 * arguments.candidates(goal, [one, two]) >> [one, two]
        1 * arguments.isMixed([one, two]) >> mixed
        (mixed ? 1 : 0) * named.differing(goal, [one, two]) >> 'differing'
        (mixed ? 1 : 0) * named.rejected(refusals, 'differing') >> []
        (mixed ? 0 : 1) * named.selected(goal, [one, two], refusals) >> [two]
        1 * named._
        0 * _

        expect:
        selected == (mixed ? [] : [two])

        where:
        mixed << [true, false]
    }

    def 'the closest candidate is called, else each one: #closest'() {
        def found = closest ? [two] : []
        def called = closest ? [two] : [one, two]

        when:
        def selected = named.selected(goal, [one, two], refusals)

        then:
        1 * named.closestByName(goal, [one, two]) >> found
        1 * named.preferred(found) >> found
        (closest ? 0 : 1) * named.preferred([one, two]) >> [one, two]
        1 * named.callable(goal, called, refusals) >> called
        1 * named._
        0 * _

        expect:
        selected == called

        where:
        closest << [true, false]
    }

    def 'two closest candidates are an ambiguity'() {
        when:
        def selected = named.selected(goal, [one, two], refusals)

        then:
        1 * named.closestByName(goal, [one, two]) >> [one, two]
        1 * named.preferred([one, two]) >> [one, two]
        1 * named.ambiguity(goal, [one, two]) >> 'ambiguous'
        1 * named.rejected(refusals, 'ambiguous') >> []
        1 * named._
        0 * _

        expect:
        selected == []
    }

    def 'a rejected selection is refused with its text'() {
        when:
        def selected = named.rejected(refusals, 'why')

        then:
        1 * named.refuse(refusals, 'why', 'Give the methods different names') >> {}
        1 * named._
        0 * _

        expect:
        selected == []
    }

    def 'the candidates that take the arguments by subtyping come first, then the most specific one: #phase'() {
        def phases = 0

        when:
        def found = named.closestByName(goal, [one, two])

        then:
        (phase * 2) * arguments.takes(goal, { it in [one, two] }) { it != null } >> {
            GoalKey key, Structure.Offer offer, BiPredicate takes -> offer == two && ++phases == phase
        }
        1 * specificity.mostSpecific([two], { it != null }, ctx) >> [two]
        1 * named._
        0 * _

        expect:
        found == [two]

        where:
        phase << [1, 2]
    }

    def 'without a candidate that takes the arguments, none is closest'() {
        when:
        def found = named.closestByName(goal, [one, two])

        then:
        (2 * 2) * arguments.takes(goal, { it in [one, two] }) { it != null } >> false
        1 * named._
        0 * _

        expect:
        found == []
    }

    def 'the difference is in the text'() {
        when:
        def text = named.differing(goal, [one])

        then:
        1 * named.names(goal, [one]) >> 'names'
        1 * named._
        0 * _

        expect:
        text == 'names, which take different parameters'
    }

    private static Rule rule(final String parameter, final String result) {
        Rule.of(Rule.Kind.CALL, parameter, 1, CODE, Premise.from(type(parameter))).returning(type(result))
    }

    private static Receiver receiverAt(final int position) {
        position == 0 ? ThisReceiver.INSTANCE : new FieldReceiver('texts', position)
    }

    private Structure.Offer offer(final String parameter, final String result) {
        new Structure.Offer(Specification, rule(parameter, result))
    }
}
