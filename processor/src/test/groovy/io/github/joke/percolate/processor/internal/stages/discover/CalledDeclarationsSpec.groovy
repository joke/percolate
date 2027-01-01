package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.method.Receiver
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.method.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

import static javax.lang.model.element.Modifier.ABSTRACT

/** The declarations of a called method must say the same at its parameters. */
@Tag('unit')
class CalledDeclarationsSpec extends Specification {

    SharedSignatures signatures = Mock()
    CallParameters parameters = Mock()
    CallableMethodFilter filter = Mock()
    MapperContext ctx = Mock()
    CalledDeclarations declarations = new CalledDeclarations(signatures, parameters, filter)

    def 'the callable methods of each receiver are checked together, each one time'() {
        CalledDeclarations subject = Spy(constructorArgs: [signatures, parameters, filter])
        def receiver = new FieldReceiver('texts', 1)
        def mine = resolved()
        def first = resolved()
        def second = resolved()
        def hidden = resolved()
        def own = descriptor(mine, ThisReceiver.INSTANCE)
        def one = descriptor(first, receiver)
        def two = descriptor(second, receiver)
        def uncallable = descriptor(hidden, receiver)

        when:
        subject.check(ctx, [own, one, uncallable, two, one])

        then:
        1 * filter.isCallable(own) >> true
        2 * filter.isCallable(one) >> true
        1 * filter.isCallable(two) >> true
        1 * filter.isCallable(uncallable) >> false
        1 * subject.check(ctx, ThisReceiver.INSTANCE, [mine]) >> { }
        1 * subject.check(ctx, receiver, [first, second]) >> { }
        1 * subject._
        0 * _
    }

    def 'a group is reported if it is not left to the mapper and says different things: left #left, same #same'() {
        CalledDeclarations subject = Spy(constructorArgs: [signatures, parameters, filter])
        def method = resolved()
        def again = resolved()

        when:
        subject.check(ctx, ThisReceiver.INSTANCE, [method, again])

        then:
        1 * signatures.groups([method, again]) >> [[method, again]]
        1 * subject.isLeftToTheMapper(ThisReceiver.INSTANCE, [method, again]) >> left
        (left ? 0 : 1) * subject.sayTheSame(ctx, [method, again]) >> same
        reports * subject.report(ctx, ThisReceiver.INSTANCE, method) >> { }
        1 * subject._
        0 * _

        where:
        left  | same  | reports
        true  | false | 0
        false | true  | 0
        false | false | 1
    }

    def 'only a group of abstract methods of the mapper is left to its own rule: #kind'() {
        ExecutableElement first = Mock()
        ExecutableElement second = Mock()

        when:
        def left = declarations.isLeftToTheMapper(receiver, [resolved(first), resolved(second)])

        then:
        (0..1) * first.modifiers >> ([ABSTRACT] as Set)
        (0..1) * second.modifiers >> (modifiers as Set)
        0 * _

        expect:
        left == expected

        where:
        kind                | receiver                   | modifiers  | expected
        'the mapper'        | ThisReceiver.INSTANCE      | [ABSTRACT] | true
        'a body'            | ThisReceiver.INSTANCE      | []         | false
        'a used type'       | new FieldReceiver('f', 1)  | [ABSTRACT] | false
    }

    def 'one declaration says the same without a question'() {
        when:
        def same = declarations.sayTheSame(ctx, [resolved()])

        then:
        0 * _

        expect:
        same
    }

    def 'declarations say the same with equal keys and an equal only-by-name: #kind'() {
        def first = resolved()
        def second = resolved()

        when:
        def same = declarations.sayTheSame(ctx, [first, second])

        then:
        1 * parameters.keys(ctx, first) >> [Optional.of('a')]
        1 * parameters.isOnlyByName(ctx, first) >> false
        1 * parameters.keys(ctx, second) >> [key]
        1 * parameters.isOnlyByName(ctx, second) >> onlyByName
        0 * _

        expect:
        same == expected

        where:
        kind           | key              | onlyByName | expected
        'equal'        | Optional.of('a') | false      | true
        'another key'  | Optional.of('b') | false      | false
        'no key'       | Optional.empty() | false      | false
        'only by name' | Optional.of('a') | true       | false
    }

    def 'the error names the method and the type that inherits it'() {
        TypeElement type = Mock()
        ExecutableElement element = Mock()
        Name name = Mock()
        Name qualified = Mock()
        TypeMirror parameter = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [parameter], [])
        def receiver = new FieldReceiver('texts', 1)
        def expected = Diagnostic.error(
                Subjects.none(),
                "'box(java.lang.String)' is declared by two supertypes of m.Service with different mapping " +
                        'declarations. Declare the method in m.Service').asPermanent()

        when:
        declarations.report(ctx, receiver, method)

        then:
        1 * ctx.containerOf(receiver) >> type
        1 * type.qualifiedName >> qualified
        2 * qualified.toString() >> 'm.Service'
        1 * element.simpleName >> name
        1 * name.toString() >> 'box'
        1 * parameter.toString() >> 'java.lang.String'
        1 * ctx.report(expected)
        0 * _
    }

    private ResolvedMethod resolved() {
        ExecutableElement element = Mock()
        resolved(element)
    }

    private ResolvedMethod resolved(final ExecutableElement element) {
        new ResolvedMethod(element, Stub(TypeMirror), [], [])
    }

    private CandidateDescriptor descriptor(final ResolvedMethod method, final Receiver receiver) {
        new CandidateDescriptor(ElementKind.METHOD, 'map', 0, false, method.returnType, method, receiver, [] as Set, true)
    }
}
