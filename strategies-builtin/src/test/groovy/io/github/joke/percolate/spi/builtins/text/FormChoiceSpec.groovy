package io.github.joke.percolate.spi.builtins.text

import io.github.joke.percolate.spi.Answer
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.TextForm
import java.util.function.Function
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** What a strategy does with no form, one form and two forms of a type. */
@Tag('unit')
class FormChoiceSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()
    Answer withoutForm = Mock()
    Answer withForm = Mock()
    TextForm form = Mock()
    FormChoice choice = new FormChoice()

    def 'without a form, the strategy says what it does without one'() {
        when:
        def answers = choice.choose(
                [], type, Subjects.none(), ctx, { it }, { Stream.of(withoutForm) }) { Stream.of(withForm) }.toList()

        then:
        0 * _

        expect:
        answers == [withoutForm]
    }

    def 'with one form, the strategy uses it'() {
        TextForm used = null

        when:
        def answers = choice.choose(
                [form], type, Subjects.none(), ctx, { it }, { Stream.of(withoutForm) }) {
            used = it
            Stream.of(withForm)
        }.toList()

        then:
        0 * _

        expect:
        answers == [withForm]
        used.is(form)
    }

    def 'two forms are refused, with the names of both'() {
        TextForm other = new StringText()
        Function two = Mock()
        Answer refused = Mock()
        List<Refusal> refusals = []

        when:
        def answers = choice.choose(
                [form, other], type, Subjects.none(), ctx, two, { Stream.of(withoutForm) }) { Stream.of(withForm) }.toList()

        then:
        1 * ctx.simpleName(type) >> 'Locale'
        1 * two.apply { Refusal it -> refusals.add(it) } >> refused
        0 * _

        expect:
        answers == [refused]
        !refusals[0].fallback
        refusals[0].reason.apply(null) == Optional.of('percolate finds more than one form for the text of Locale: ' +
                "${form.class.name} and ${StringText.name}")
        refusals[0].correction.apply(null) == Optional.of('Remove one of them from the processor path')
    }
}
