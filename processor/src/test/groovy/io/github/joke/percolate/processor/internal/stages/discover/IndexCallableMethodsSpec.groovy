package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.method.CallParameter
import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.method.ThisReceiver
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.util.Types

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.type

/** The two queries over the callable methods: by the return type and by the name. */
@Tag('unit')
class IndexCallableMethodsSpec extends Specification {

    private static final TypeUse RESULT = type('Result')

    Types types = Mock()

    def own = descriptor('text', ThisReceiver.INSTANCE, 'String')
    def overload = descriptor('text', ThisReceiver.INSTANCE, 'Integer')
    def used = descriptor('text', new FieldReceiver('texts', 1), 'String')
    def other = descriptor('other', ThisReceiver.INSTANCE, 'String')
    IndexCallableMethods index = new IndexCallableMethods([own, overload, used, other], { [] }, { RESULT }, { Optional.empty() }, { false }, types)

    def 'named returns overloads and used methods'() {
        when:
        def found = index.named('text').toList()

        then:
        0 * _

        expect:
        found == [candidate(own), candidate(overload), candidate(used)]
    }

    def 'named returns nothing for an unknown name'() {
        expect:
        index.named('missing').toList() == []
    }

    def 'producing returns each method whose result is assignable'() {
        def demanded = type('Text')

        when:
        def found = index.producing(demanded).toList()

        then:
        4 * types.isAssignable({ it != null }, demanded.type) >> { result, target -> result.toString() == 'Integer' }
        0 * _

        expect:
        found == [candidate(overload)]
    }

    def 'a method that is called only by its name is no answer by type'() {
        def demanded = type('Text')
        def subject = new IndexCallableMethods([own, used], { [] }, { RESULT }, { Optional.empty() }, { it == own.method }, types)

        when:
        def produced = subject.producing(demanded).toList()
        def named = subject.named('text').toList()

        then:
        1 * types.isAssignable({ it != null }, demanded.type) >> true
        0 * _

        expect:
        produced == [candidate(used)]
        named == [candidate(own), candidate(used)]
    }

    def 'each candidate has its own parameters and reason, also if the methods are equal'() {
        def first = new CandidateDescriptor(
                ElementKind.METHOD, 'text', 1, false, own.returnType, own.method, new FieldReceiver('first', 1),
                [] as Set, true)
        def second = new CandidateDescriptor(
                ElementKind.METHOD, 'text', 1, false, own.returnType, own.method, new FieldReceiver('second', 2),
                [] as Set, true)
        def taken = new CallParameter('value', type('Integer'), Optional.empty())
        def other = new CallParameter('value', type('Long'), Optional.empty())
        def subject = new IndexCallableMethods(
                [first, second], { it.is(first) ? [taken] : [other] }, { it.is(first) ? taken.type : other.type },
                { it.is(first) ? Optional.of('no names') : Optional.empty() }, { false }, types)

        expect:
        subject.named('text').toList()*.parameters == [[taken], [other]]
        subject.named('text').toList()*.result == [taken.type, other.type]
        subject.named('text').toList()*.unnamed == [Optional.of('no names'), Optional.empty()]
    }

    private static MethodCandidate candidate(final CandidateDescriptor descriptor) {
        new MethodCandidate(descriptor.method, descriptor.receiver, [], RESULT, Optional.empty())
    }

    private static CandidateDescriptor descriptor(final String name, final Object receiver, final String result) {
        def element = method(name, type(result).type)
        new CandidateDescriptor(ElementKind.METHOD, name, 1, false, element.returnType, resolved(element), receiver, [] as Set, true)
    }
}
