package io.github.joke.percolate.processor.internal.stages.discover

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
                candidate(METHOD, 0, false, irrelevant, noArg),
                candidate(METHOD, 2, false, irrelevant, pair),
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
                candidate(METHOD, 1, false, stringReturn, describe),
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

    private CandidateDescriptor candidate(
            final ElementKind kind, final int parameterCount, final boolean enclosingIsObject,
            final TypeMirror returnType, final ResolvedMethod method) {
        new CandidateDescriptor(kind, parameterCount, enclosingIsObject, returnType, method)
    }
}
