package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types

import static javax.lang.model.element.ElementKind.CONSTRUCTOR
import static javax.lang.model.element.ElementKind.FIELD
import static javax.lang.model.element.ElementKind.METHOD
import static javax.lang.model.element.Modifier.PRIVATE
import static javax.lang.model.element.Modifier.PROTECTED
import static javax.lang.model.element.Modifier.PUBLIC
import static javax.lang.model.element.Modifier.STATIC

/**
 * {@link CallableMethodFilter} (and the {@link IndexCallableMethods} view it builds) unit-tested on plain
 * {@link CandidateDescriptor}s: it keeps every non-{@code Object} {@code METHOD}, and {@code producing} answers with
 * the ones whose return type is assignable to the demand, each carrying the {@link ThisReceiver}. Arity — including
 * any {@code @Ambient} adjustment — is left entirely to {@code MethodCallBridge} (design D7 of change
 * {@code decouple-engine-from-strategy-semantics}: the processor reads no user-facing annotation), so this filter no
 * longer discriminates on parameter count. Assignability is the one seam question — a single stub on a mocked
 * {@link Types} — while every return-type/output {@link TypeMirror} and {@link ExecutableElement} stays an opaque,
 * never-stubbed token.
 */
@Tag('unit')
class CallableMethodFilterSpec extends Specification {

    Types types = Mock()
    CallableMethodFilter filter = new CallableMethodFilter(types)

    def 'keeps every non-Object method regardless of arity; producing answers the assignable ones with a this-receiver'() {
        def makeHuman = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        def noArg = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        def pair = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        def equalsObject = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        def field = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        TypeMirror humanReturn = Mock()
        TypeMirror irrelevant = Mock()
        TypeMirror output = Mock()
        def descriptors = [
                candidate(METHOD, 1, false, humanReturn, makeHuman),
                candidate(METHOD, 0, false, irrelevant, noArg, 'noArg'),
                candidate(METHOD, 2, false, irrelevant, pair, 'pair'),
                candidate(METHOD, 1, true, irrelevant, equalsObject),
                candidate(FIELD, 1, false, irrelevant, field),
        ]

        when:
        def result = filter.filter(descriptors).producing(output).toList()

        then: 'every non-Object METHOD survives the filter and reaches the assignability check'
        1 * types.isAssignable(humanReturn, output) >> true
        1 * types.isAssignable(irrelevant, output) >> false
        1 * types.isAssignable(irrelevant, output) >> false
        0 * _

        expect:
        result*.method == [makeHuman]
        result*.receiver == [ThisReceiver.INSTANCE]
    }

    def 'producing drops a surviving candidate whose return type is not assignable to the demand'() {
        def makeHuman = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        def describe = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        TypeMirror humanReturn = Mock()
        TypeMirror stringReturn = Mock()
        TypeMirror output = Mock()
        def descriptors = [
                candidate(METHOD, 1, false, humanReturn, makeHuman),
                candidate(METHOD, 1, false, stringReturn, describe, 'describe'),
        ]

        when:
        def result = filter.filter(descriptors).producing(output).toList()

        then:
        1 * types.isAssignable(humanReturn, output) >> false
        1 * types.isAssignable(stringReturn, output) >> true
        0 * _

        expect:
        result*.method == [describe]
    }

    def 'a duplicate candidate is indexed once'() {
        def method = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        TypeMirror returnType = Mock()
        TypeMirror output = Mock()
        def descriptors = [
                candidate(METHOD, 1, false, returnType, method),
                candidate(METHOD, 1, false, returnType, method),
        ]

        when:
        def result = filter.filter(descriptors).producing(output).toList()

        then:
        1 * types.isAssignable(returnType, output) >> true
        0 * _

        expect:
        result*.method == [method]
    }

    def 'isCallable requires a non-Object METHOD, regardless of parameter count'() {
        def method = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        TypeMirror returnType = Mock()

        when:
        def actual = filter.isCallable(candidate(kind, params, onObject, returnType, method))

        then:
        0 * _

        expect:
        actual == expected

        where:
        kind        | params | onObject | expected
        METHOD      | 1      | false    | true
        METHOD      | 0      | false    | true
        METHOD      | 2      | false    | true
        METHOD      | 1      | true     | false
        FIELD       | 1      | false    | false
        CONSTRUCTOR | 1      | false    | false
    }

    def 'a method of a used type is callable only as an accessible instance method'() {
        def descriptor = used('helper', modifiers, samePackage, signature(Mock(TypeMirror)))

        when:
        def actual = filter.isCallable(descriptor)

        then:
        0 * _

        expect:
        actual == expected

        where:
        modifiers           | samePackage | expected
        [PUBLIC]            | false       | true
        []                  | true        | true
        []                  | false       | false
        [PROTECTED]         | true        | true
        [PROTECTED]         | false       | false
        [PRIVATE]           | true        | false
        [PUBLIC, STATIC]    | true        | false
    }

    def 'a protected method of a different package is callable only as a method of the mapper itself: #own'() {
        def method = signature(Mock(TypeMirror))
        def receiver = own ? ThisReceiver.INSTANCE : new FieldReceiver('helper', 1)
        def descriptor = new CandidateDescriptor(
                METHOD, 'map', 0, false, method.returnType, method, receiver, [PROTECTED] as Set, false)

        expect:
        filter.isOwnProtected(descriptor) == own
        filter.isCallable(descriptor) == own

        where:
        own << [true, false]
    }

    def 'a #modifier method of the mapper itself is not callable'() {
        def method = signature(Mock(TypeMirror))
        def descriptor = new CandidateDescriptor(
                METHOD, 'map', 0, false, method.returnType, method, ThisReceiver.INSTANCE, [modifier] as Set, true)

        expect:
        !filter.isCallable(descriptor)

        where:
        modifier << [PRIVATE, STATIC]
    }

    def 'one method that a type inherits two times is one candidate'() {
        TypeMirror view = Mock()
        TypeMirror customer = Mock()
        def first = used('first', [PUBLIC], true, signature(view, customer))
        def again = used('first', [PUBLIC], true, signature(view, customer))

        when:
        def result = filter.withoutRepetition([first, again])

        then:
        1 * types.isSameType(view, view) >> true
        1 * types.isSameType(customer, customer) >> true
        0 * _

        expect:
        result == [first]
    }

    def 'equal methods of different receivers or with different names all stay'() {
        TypeMirror view = Mock()
        def mine = own(signature(view))
        def other = candidate(METHOD, 0, false, view, signature(view), 'other')
        def first = used('first', [PUBLIC], true, signature(view))
        def second = used('second', [PUBLIC], true, signature(view))

        when:
        def result = filter.withoutRepetition([mine, other, first, second])

        then:
        0 * _

        expect:
        result == [mine, other, first, second]
    }

    def 'isSameCall is false for one name with different types'() {
        TypeMirror view = Mock()
        TypeMirror other = Mock()

        when:
        def same = filter.isSameCall(own(signature(view)), own(signature(other)))

        then:
        1 * types.isSameType(view, other) >> false
        0 * _

        expect:
        !same
    }

    def 'different return types, parameter types or arities are different signatures'() {
        TypeMirror view = Mock()
        TypeMirror dogView = Mock()
        TypeMirror dog = Mock()
        TypeMirror animal = Mock()

        when:
        def sameReturn = filter.isSameSignature(own(signature(dogView, dog)), own(signature(view, dog)))
        def sameParameter = filter.isSameSignature(own(signature(view, dog)), own(signature(view, animal)))
        def sameArity = filter.isSameSignature(own(signature(view, dog)), own(signature(view)))

        then:
        1 * types.isSameType(dogView, view) >> false
        1 * types.isSameType(view, view) >> true
        1 * types.isSameType(dog, animal) >> false
        0 * _

        expect:
        !sameReturn
        !sameParameter
        !sameArity
    }

    private CandidateDescriptor candidate(
            final ElementKind kind, final int parameterCount, final boolean enclosingIsObject,
            final TypeMirror returnType, final ResolvedMethod method, final String name = 'map') {
        new CandidateDescriptor(
                kind, name, parameterCount, enclosingIsObject, returnType, method, ThisReceiver.INSTANCE, [] as Set, true)
    }

    private CandidateDescriptor used(String field, List modifiers, boolean samePackage, ResolvedMethod method) {
        new CandidateDescriptor(
                METHOD, 'map', method.parameterTypes.size(), false, method.returnType, method,
                new FieldReceiver(field, 1),
                modifiers as Set, samePackage)
    }

    private CandidateDescriptor own(ResolvedMethod method) {
        candidate(METHOD, method.parameterTypes.size(), false, method.returnType, method)
    }

    private ResolvedMethod signature(TypeMirror returnType, TypeMirror... parameterTypes) {
        new ResolvedMethod(Mock(ExecutableElement), returnType, parameterTypes.toList(), [])
    }
}
