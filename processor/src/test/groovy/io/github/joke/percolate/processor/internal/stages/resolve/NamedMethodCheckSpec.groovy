package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.NamedMethod
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.type

/** The name that a binding gives with using is resolved before the search. */
@Tag('unit')
class NamedMethodCheckSpec extends Specification {

    Suggestions suggestions = Mock()
    MapperContext context = Mock()
    CallableMethods methods = Mock()
    @Subject
    NamedMethodCheck check = Spy(constructorArgs: [suggestions])

    def named = new NamedMethod('conv', Subjects.none())

    def 'a name of a method that can be called is correct'() {
        when:
        def error = check.check(named, context)

        then:
        1 * context.callableMethods >> methods
        1 * methods.named('conv') >> Stream.of(new MethodCandidate(resolved(method('conv', type('R').type)), ThisReceiver.INSTANCE))
        1 * check.check(named, context)
        0 * _

        expect:
        error.empty
    }

    def 'another name is an error: unusable #unusable'() {
        when:
        def error = check.check(named, context)

        then:
        1 * context.callableMethods >> methods
        1 * methods.named('conv') >> Stream.empty()
        1 * check.unusable('conv', context) >> Optional.ofNullable(unusable)
        asked * check.unknown('conv', context) >> 'unknown'
        1 * check.check(named, context)
        0 * _

        expect:
        error.get() == new NameError(Subjects.none(), expected)

        where:
        unusable | asked || expected
        'hidden' | 0     || 'hidden'
        null     | 1     || 'unknown'
    }

    def 'a method that cannot be called says why'() {
        def hidden = method('conv', type('R').type)
        def other = method('other', type('R').type)

        when:
        def reason = check.unusable('conv', context)

        then:
        1 * context.unusableMethods >> [resolved(other), resolved(hidden)]
        1 * check.unusable('conv', context)
        0 * _

        expect:
        reason == Optional.of('using = "conv" names \'conv()\', which is not visible to the generated class, so ' +
                'percolate cannot call it')
    }

    def 'an unknown name proposes a similar one'() {
        when:
        def text = check.unknown('conv', context)

        then:
        1 * context.methodNames >> ['cone']
        1 * suggestions.proposal('', 'conv', ['cone']) >> ' Did you mean \'cone\'?'
        1 * check.unknown('conv', context)
        0 * _

        expect:
        text == 'using = "conv": no method with the name \'conv\' exists in the mapper or in a used type. Did you mean \'cone\'?'
    }
}
