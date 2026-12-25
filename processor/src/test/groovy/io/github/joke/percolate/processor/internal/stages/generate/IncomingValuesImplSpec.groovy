package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * The values that reach the code of one step, and the same through the context of a complete body.
 */
@Tag('unit')
class IncomingValuesImplSpec extends Specification {

    Locals locals = Mock()
    CodeBlock first = CodeBlock.of('a')
    CodeBlock second = CodeBlock.of('b')

    IncomingValuesImpl values(final List<CodeBlock> positional) {
        new IncomingValuesImpl(positional, [left: first], [key: second], locals)
    }

    def 'one value is the single one'() {
        expect:
        values([first]).single() == first
    }

    def 'single fails for #count values'() {
        when:
        values(positional).single()

        then:
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message.startsWith(message)

        where:
        count | positional                                  || message
        0     | []                                          || 'single() called with no positional entries'
        2     | [CodeBlock.of('a'), CodeBlock.of('b')]      || 'single() called with 2 positional entries'
    }

    def 'values are found by position, slot and member key'() {
        def subject = values([first, second])

        expect:
        subject.byGroupPosition(1) == second
        subject.byName('left') == first
        subject.member('key') == second
    }

    def 'an unknown #what fails'() {
        when:
        action(values([]))

        then:
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message == message

        where:
        what     | action                    || message
        'slot'   | { it.byName('right') }    || 'No incoming value for slot: right'
        'member' | { it.member('other') }    || 'No member reference for dedup key: other'
    }

    def 'the name of a lambda variable comes from the locals'() {
        TypeMirror type = Mock()

        when:
        def name = values([]).lambdaName(type)

        then:
        1 * locals.lambdaName(type) >> 'x'
        0 * _

        expect:
        name == 'x'
    }

    def 'the context of a body delegates each question'() {
        io.github.joke.percolate.spi.IncomingValues incoming = Mock()
        TypeMirror type = Mock()
        def context = new BodyRenderContextImpl(incoming, javax.lang.model.SourceVersion.RELEASE_11)

        when:
        def results = [
            context.single(), context.byGroupPosition(2), context.byName('n'), context.member('m'), context.lambdaName(type)
        ]

        then:
        1 * incoming.single() >> first
        1 * incoming.byGroupPosition(2) >> second
        1 * incoming.byName('n') >> first
        1 * incoming.member('m') >> second
        1 * incoming.lambdaName(type) >> 'x'
        0 * _

        expect:
        results == [first, second, first, second, 'x']
        context.sourceVersion() == javax.lang.model.SourceVersion.RELEASE_11
    }
}
