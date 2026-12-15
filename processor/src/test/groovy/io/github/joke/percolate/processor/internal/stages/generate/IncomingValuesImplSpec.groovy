package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class IncomingValuesImplSpec extends Specification {

    def 'byName returns the correct CodeBlock for a known slot name'() {
        def cb1 = CodeBlock.of('firstNameValue')
        def cb2 = CodeBlock.of('lastNameValue')
        def incoming = new IncomingValuesImpl(
                List.of(cb1, cb2),
                Map.of('firstName', cb1, 'lastName', cb2))

        when:
        def result = incoming.byName('firstName')

        then:
        0 * _

        expect:
        result == cb1
    }

    def 'byGroupPosition returns the correct CodeBlock by index'() {
        def cb1 = CodeBlock.of('first')
        def cb2 = CodeBlock.of('second')
        def incoming = new IncomingValuesImpl(
                List.of(cb1, cb2),
                Map.of())

        when:
        def result0 = incoming.byGroupPosition(0)
        def result1 = incoming.byGroupPosition(1)

        then:
        0 * _

        expect:
        result0 == cb1
        result1 == cb2
    }

    def 'single() returns the only positional entry when list has size 1'() {
        def cb = CodeBlock.of('onlyValue')
        def incoming = new IncomingValuesImpl(List.of(cb), Map.of())

        when:
        def result = incoming.single()

        then:
        0 * _

        expect:
        result == cb
    }

    def 'single() throws when list is empty'() {
        def incoming = new IncomingValuesImpl(List.of(), Map.of())

        when:
        incoming.single()

        then:
        thrown(IllegalStateException)
        0 * _
    }

    def 'single() throws when list has more than one entry'() {
        def cb1 = CodeBlock.of('first')
        def cb2 = CodeBlock.of('second')
        def incoming = new IncomingValuesImpl(List.of(cb1, cb2), Map.of())

        when:
        incoming.single()

        then:
        thrown(IllegalStateException)
        0 * _
    }

    def 'byName throws for unknown slot name'() {
        def incoming = new IncomingValuesImpl(
                List.of(CodeBlock.of('x')),
                Map.of())

        when:
        incoming.byName('unknown')

        then:
        thrown(IllegalStateException)
        0 * _
    }

    def 'member returns the correct CodeBlock for a known dedup key'() {
        def member = CodeBlock.of('FORMATTER')
        def incoming = new IncomingValuesImpl(List.of(), Map.of(), Map.of('fmt-yyyy-MM-dd', member))

        when:
        def result = incoming.member('fmt-yyyy-MM-dd')

        then:
        0 * _

        expect:
        result == member
    }

    def 'member throws for an unregistered dedup key'() {
        def incoming = new IncomingValuesImpl(List.of(), Map.of(), Map.of())

        when:
        incoming.member('unknown')

        then:
        thrown(IllegalStateException)
        0 * _
    }

    def 'of() creates an IncomingValues with a single entry'() {
        def cb = CodeBlock.of('singleValue')

        when:
        def incoming = IncomingValuesImpl.of(cb)

        then:
        0 * _

        expect:
        incoming.single() == cb
    }
}
