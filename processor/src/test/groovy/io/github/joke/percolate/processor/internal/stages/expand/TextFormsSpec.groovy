package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.conversion.TextForm
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** The one form for the text of a type, or a refusal that names two. */
@Tag('unit')
class TextFormsSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeUse type = TypeUse.nonNull(Mock(TypeMirror))
    TextForm first = Mock()
    TextForm second = Mock()
    TextForms forms = new TextForms([first, second])

    def 'the forms of a type are those that match it: #matching'() {
        when:
        def found = forms.matching(type, ctx)

        then:
        1 * first.matches(type, ctx) >> (matching > 0)
        1 * second.matches(type, ctx) >> (matching > 1)
        0 * _

        expect:
        found == [first, second].take(matching)

        where:
        matching << [0, 1, 2]
    }

    def 'a type without a form has none'() {
        TextForms subject = Spy(constructorArgs: [[]])

        when:
        def found = subject.one(type, ctx)

        then:
        1 * subject.matching(type, ctx) >> []
        1 * subject._
        0 * _

        expect:
        found.empty
    }

    def 'the one form of a type is given'() {
        TextForms subject = Spy(constructorArgs: [[]])

        when:
        def found = subject.one(type, ctx)

        then:
        1 * subject.matching(type, ctx) >> [first]
        1 * subject._
        0 * _

        expect:
        found == Optional.of(first)
    }

    def 'two forms refuse the goal'() {
        TextForms subject = Spy(constructorArgs: [[]])
        def refusal = io.github.joke.percolate.spi.conversion.Refusal.of(Subjects.none(), 'two')

        when:
        subject.one(type, ctx)

        then:
        1 * subject.matching(type, ctx) >> [first, second]
        1 * subject.refused([first, second], type, ctx) >> new TwoTextFormsException('two', refusal)
        1 * subject._
        def thrown = thrown(TwoTextFormsException)
        0 * _

        expect:
        thrown.refusal.is(refusal)
    }

    def 'the refusal names both forms and the solution, and the message is its text'() {
        when:
        def refused = forms.refused([first, second], type, ctx)
        def refusal = refused.refusal

        then:
        1 * ctx.simpleName(type) >> 'Locale'
        0 * _

        expect:
        refusal.subject == Subjects.none()
        !refusal.fallback
        refusal.reason.apply(null) == Optional.of('percolate finds more than one form for the text of Locale: ' +
                "${first.class.name} and ${second.class.name}")
        refusal.correction.apply(null) == Optional.of('Remove one of them from the processor path')
        refused.message == refusal.reason.apply(null).get()
    }

    def 'a type has two forms only if more than one matches: #matching'() {
        TextForms subject = Spy(constructorArgs: [[]])

        when:
        def two = subject.hasTwo(type, ctx)

        then:
        1 * subject.matching(type, ctx) >> [first, second].take(matching)
        1 * subject._
        0 * _

        expect:
        two == (matching == 2)

        where:
        matching << [0, 1, 2]
    }
}
