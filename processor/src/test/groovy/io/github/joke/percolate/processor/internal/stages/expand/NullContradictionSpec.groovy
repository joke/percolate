package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Place
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Why a source does not feed its declared target: it can be absent, or a type argument has a different nullness.
 */
@Tag('unit')
class NullContradictionSpec extends Specification {

    ResolveCtx ctx = Mock()
    ResultCheck resultCheck = Mock()
    @Subject
    NullContradiction contradiction = new NullContradiction(ctx, resultCheck)

    Place place = Mock()

    def 'a goal without a source has no contradiction'() {
        when:
        def refusal = contradiction.refusalOf(key(), [])

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'a goal whose option a rule uses has no contradiction'() {
        NullContradiction subject = Spy(constructorArgs: [ctx, resultCheck])
        def goal = key(source: nullable('A'))

        when:
        def refusal = subject.refusalOf(goal, [])

        then:
        1 * subject.usesOption(goal, []) >> true
        1 * subject._
        0 * _

        expect:
        refusal.empty
    }

    def 'the absent source is explained before the parts: absent #absent'() {
        NullContradiction subject = Spy(constructorArgs: [ctx, resultCheck])
        def goal = key(source: nullable('A'), target: type('C'))
        def refusal = Refusal.of(Subjects.none(), 'absent')

        when:
        def found = subject.refusalOf(goal, [])

        then:
        1 * subject.usesOption(goal, []) >> false
        1 * subject.absence(type('C'), nullable('A')) >> (absent ? Optional.of(refusal) : Optional.empty())
        (absent ? 0 : 1) * subject.differentParts(nullable('A'), type('C')) >> Optional.of(refusal)
        1 * subject._
        0 * _

        expect:
        found == Optional.of(refusal)

        where:
        absent << [true, false]
    }

    def 'only a rule that makes the target and uses an option of the goal handles the absence: #kind, #consumed'() {
        def option = DirectiveInput.scalar('defaultValue', 'x', Subjects.none())
        def goal = key(binding: binding(options: [option]))
        def used = Rule.of(kind, 'r', 1, CODE).withConsumed((consumed ? [option] : []) as Set)

        expect:
        contradiction.usesOption(goal, [used]) == expected

        where:
        kind              | consumed | expected
        Rule.Kind.BUILD   | true     | true
        Rule.Kind.BUILD   | false    | false
        Rule.Kind.CONVERT | true     | false
    }

    def 'a source that can be null refuses a target that takes no absence'() {
        def target = type('C')
        def source = nullable('A')

        when:
        def refusal = contradiction.absence(target, source).get()
        def text = refusal.reason.apply(place)
        def correction = refusal.correction.apply(place)

        then:
        1 * ctx.containerOf(target) >> Optional.empty()
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        1 * resultCheck.nullableTarget(place, "add a method such as '${target.text()} convert(${source.text()} source)'") >> 'the advice'
        0 * _

        expect:
        refusal.subject.is(Subjects.none())
        text == Optional.of("the source of the target 'slot' can be null, but the target is not @Nullable")
        correction == Optional.of('the advice')
    }

    def 'an Optional source that can be empty gets a message for an Optional'() {
        def target = type('C')
        def source = type('Optional', target)

        when:
        def refusal = contradiction.absence(target, source).get()
        def text = refusal.reason.apply(place)

        then:
        1 * ctx.containerOf(target) >> Optional.empty()
        1 * ctx.containerOf(source) >> Optional.of(new ContainerView(Mock(Presence), source))
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        0 * _

        expect:
        text.get().startsWith("the source of the target 'slot' can be empty")
    }

    def 'a source that is always present is no contradiction'() {
        when:
        def refusal = contradiction.absence(type('C'), type('A'))

        then:
        1 * ctx.containerOf(type('C')) >> Optional.empty()
        1 * ctx.containerOf(type('A')) >> Optional.empty()
        0 * _

        expect:
        refusal.empty
    }

    def 'a target that takes an absent value has no contradiction'() {
        def target = type('Optional', type('A'))

        when:
        def presence = contradiction.absence(target, nullable('A'))
        def marked = contradiction.absence(nullable('C'), nullable('A'))

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(Mock(Presence), target))
        0 * _

        expect:
        presence.empty
        marked.empty
    }

    def 'a sequence does not stand for an absent value'() {
        def target = type('List', type('A'))

        when:
        def accepts = contradiction.acceptsAbsence(target)

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(Mock(Sequence), target))
        0 * _

        expect:
        !accepts
    }

    def 'an intermediate value gets no text, because the author did not declare it'() {
        when:
        def text = contradiction.declared({ 'text' }) { 'advice' }.reason.apply(place)

        then:
        1 * place.declared >> false
        0 * _

        expect:
        text.empty
    }

    def 'a source that differs only in a type argument is a contradiction: #assignable, #fits'() {
        def source = type('ArrayList', nullable('String'))
        def target = type('List', type('String')).withNullness(io.github.joke.percolate.spi.type.Nullability.NULLABLE)

        when:
        def refusal = contradiction.differentParts(source, target)

        then:
        1 * ctx.isAssignableType(source, target) >> assignable
        calls * ctx.fits(source.withNullness(target.nullness), target) >> fits
        0 * _

        expect:
        refusal.present == present

        where:
        assignable | fits  | calls | present
        true       | false | 1     | true
        true       | true  | 1     | false
        false      | false | 0     | false
    }

    def 'the text for different parts names the place and both types'() {
        def source = type('List', nullable('A'))
        def target = type('List', type('A'))

        when:
        def refusal = contradiction.differentParts(source, target).get()
        def text = refusal.reason.apply(place)
        def correction = refusal.correction.apply(place)

        then:
        1 * ctx.isAssignableType(source, target) >> true
        1 * ctx.fits(source, target) >> false
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        0 * _

        expect:
        text == Optional.of(
                "the source of the target 'slot' has the type ${source.text()}, but the target has the type ${target.text()}"
                        .toString())
        correction == Optional.of('Declare the same nullness, or add a method that converts it')
    }

    def 'a type without arguments has no parts to compare'() {
        def raw = type('A')
        def described = type('List', raw)

        when:
        def answers = [[raw, raw], [raw, described], [described, raw], [described, described]]
                .collect { source, demanded -> contradiction.hasNoParts(source, demanded) }

        then:
        0 * _

        expect:
        answers == [true, true, true, false]
    }

    def 'the message for a source that can be #absent names the target'() {
        expect:
        contradiction.message("the target 'name' in map(X)", isNullable) ==
                "the source of the target 'name' in map(X) can be ${absent}, but the target is not @Nullable"

        where:
        isNullable | absent
        true       | 'null'
        false      | 'empty'
    }
}
