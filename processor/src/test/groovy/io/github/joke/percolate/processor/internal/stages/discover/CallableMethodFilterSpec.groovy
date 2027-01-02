package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.method.CallParameter
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.method.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types

import static javax.lang.model.element.Modifier.ABSTRACT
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
    SharedSignatures signatures = Mock()
    CallParameters parameters = Mock()
    CallResults results = Mock()
    MapperContext ctx = Mock()
    CallableMethodFilter filter = new CallableMethodFilter(types, signatures, parameters, results)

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
        def result = filter.filter(ctx, descriptors).producing(TypeUse.nonNull(output)).toList()

        then: 'every non-Object METHOD survives the filter and reaches the assignability check'
        1 * signatures.groups([makeHuman, noArg, pair]) >> [[makeHuman], [noArg], [pair]]
        1 * signatures.satisfyingAll([makeHuman]) >> Optional.of(makeHuman)
        1 * signatures.satisfyingAll([noArg]) >> Optional.of(noArg)
        1 * signatures.satisfyingAll([pair]) >> Optional.of(pair)
        1 * types.isAssignable(humanReturn, output) >> true
        1 * types.isAssignable(irrelevant, output) >> false
        1 * types.isAssignable(irrelevant, output) >> false
        9 * signatures.isSame({ it != null }) { it != null } >> { first, second -> first.is(second) }
        1 * parameters.of(ctx, makeHuman, [makeHuman]) >> []
        1 * results.of(ctx, makeHuman, [makeHuman]) >> TypeUse.nonNull(Mock(TypeMirror))
        1 * parameters.isOnlyByName(ctx, makeHuman) >> false
        1 * parameters.unnamed(ctx, ThisReceiver.INSTANCE, makeHuman, [makeHuman]) >> Optional.empty()
        1 * parameters.of(ctx, noArg, [noArg]) >> []
        1 * results.of(ctx, noArg, [noArg]) >> TypeUse.nonNull(Mock(TypeMirror))
        1 * parameters.isOnlyByName(ctx, noArg) >> false
        1 * parameters.unnamed(ctx, ThisReceiver.INSTANCE, noArg, [noArg]) >> Optional.empty()
        1 * parameters.of(ctx, pair, [pair]) >> []
        1 * results.of(ctx, pair, [pair]) >> TypeUse.nonNull(Mock(TypeMirror))
        1 * parameters.isOnlyByName(ctx, pair) >> false
        1 * parameters.unnamed(ctx, ThisReceiver.INSTANCE, pair, [pair]) >> Optional.empty()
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
        def result = filter.filter(ctx, descriptors).producing(TypeUse.nonNull(output)).toList()

        then:
        1 * signatures.groups([makeHuman, describe]) >> [[makeHuman], [describe]]
        1 * signatures.satisfyingAll([makeHuman]) >> Optional.of(makeHuman)
        1 * signatures.satisfyingAll([describe]) >> Optional.of(describe)
        1 * types.isAssignable(humanReturn, output) >> false
        1 * types.isAssignable(stringReturn, output) >> true
        4 * signatures.isSame({ it != null }) { it != null } >> { first, second -> first.is(second) }
        1 * parameters.of(ctx, makeHuman, [makeHuman]) >> []
        1 * results.of(ctx, makeHuman, [makeHuman]) >> TypeUse.nonNull(Mock(TypeMirror))
        1 * parameters.isOnlyByName(ctx, makeHuman) >> false
        1 * parameters.unnamed(ctx, ThisReceiver.INSTANCE, makeHuman, [makeHuman]) >> Optional.empty()
        1 * parameters.of(ctx, describe, [describe]) >> []
        1 * results.of(ctx, describe, [describe]) >> TypeUse.nonNull(Mock(TypeMirror))
        1 * parameters.isOnlyByName(ctx, describe) >> false
        1 * parameters.unnamed(ctx, ThisReceiver.INSTANCE, describe, [describe]) >> Optional.empty()
        0 * _

        expect:
        result*.method == [describe]
    }

    def 'the kept candidate has all declarations of its method'() {
        def declared = signature(Mock(TypeMirror))
        def again = signature(Mock(TypeMirror))

        when:
        filter.filter(ctx, [own(declared), own(again)])

        then:
        1 * signatures.groups([declared, again]) >> [[declared, again]]
        1 * signatures.satisfyingAll([declared, again]) >> Optional.of(again)
        1 * signatures.isSame(again, declared) >> true
        1 * signatures.isSame(again, again) >> true
        1 * parameters.of(ctx, again, [declared, again]) >> []
        1 * results.of(ctx, again, [declared, again]) >> TypeUse.nonNull(Mock(TypeMirror))
        1 * parameters.isOnlyByName(ctx, again) >> false
        1 * parameters.unnamed(ctx, ThisReceiver.INSTANCE, again, [declared, again]) >> Optional.empty()
        0 * _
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
        def result = filter.filter(ctx, descriptors).producing(TypeUse.nonNull(output)).toList()

        then:
        1 * signatures.groups([method]) >> [[method]]
        1 * signatures.satisfyingAll([method]) >> Optional.of(method)
        1 * types.isAssignable(returnType, output) >> true
        1 * signatures.isSame({ it != null }) { it != null } >> { first, second -> first.is(second) }
        1 * parameters.of(ctx, method, [method]) >> []
        1 * results.of(ctx, method, [method]) >> TypeUse.nonNull(Mock(TypeMirror))
        1 * parameters.isOnlyByName(ctx, method) >> false
        1 * parameters.unnamed(ctx, ThisReceiver.INSTANCE, method, [method]) >> Optional.empty()
        0 * _

        expect:
        result*.method == [method]
    }

    def 'two receivers with an equal method have the parameters of their own declaration'() {
        ExecutableElement element = Mock()
        TypeMirror number = Mock()
        TypeMirror total = Mock()
        TypeMirror returnType = Mock()
        TypeMirror output = Mock()
        def one = new ResolvedMethod(element, returnType, [number], [])
        def two = new ResolvedMethod(element, returnType, [total], [])
        def taken = new CallParameter('value', TypeUse.nonNull(number), Optional.empty())
        def other = new CallParameter('value', TypeUse.nonNull(total), Optional.empty())
        def first = TypeUse.nonNull(number)
        def second = TypeUse.nonNull(total)

        when:
        def result = filter.filter(ctx, [used('first', [PUBLIC], true, one), used('second', [PUBLIC], true, two)])
                .producing(TypeUse.nonNull(output))
                .toList()

        then:
        1 * signatures.groups { it[0].is(one) } >> [[one]]
        1 * signatures.groups { it[0].is(two) } >> [[two]]
        1 * signatures.satisfyingAll { it[0].is(one) } >> Optional.of(one)
        1 * signatures.satisfyingAll { it[0].is(two) } >> Optional.of(two)
        2 * signatures.isSame(one, one) >> true
        1 * parameters.of(ctx, { it.is(one) }, [one]) >> [taken]
        1 * results.of(ctx, { it.is(one) }, [one]) >> first
        1 * parameters.of(ctx, { it.is(two) }, [two]) >> [other]
        1 * results.of(ctx, { it.is(two) }, [two]) >> second
        1 * parameters.unnamed(ctx, new FieldReceiver('first', 1), { it.is(one) }, [one]) >> Optional.of('none')
        1 * parameters.unnamed(ctx, new FieldReceiver('second', 1), { it.is(two) }, [two]) >> Optional.empty()
        1 * parameters.isOnlyByName(ctx, one) >> false
        2 * types.isAssignable(returnType, output) >> true
        0 * _

        expect:
        result*.parameters == [[taken], [other]]
        result*.result == [first, second]
        result*.unnamed == [Optional.of('none'), Optional.empty()]
    }

    def 'the declarations of a method are the ones of the same receiver that are the same method'() {
        def kept = signature(Mock(TypeMirror))
        def again = signature(Mock(TypeMirror))
        def overload = signature(Mock(TypeMirror))
        def elsewhere = signature(Mock(TypeMirror))

        when:
        def result = filter.declarations(
                own(kept), [own(kept), own(again), own(overload), used('first', [PUBLIC], true, elsewhere)])

        then:
        1 * signatures.isSame(kept, kept) >> true
        1 * signatures.isSame(kept, again) >> true
        1 * signatures.isSame(kept, overload) >> false
        0 * _

        expect:
        result == [kept, again]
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

    def 'one method that a type inherits two times is one candidate, of the declaration that satisfies both'() {
        def declared = signature(Mock(TypeMirror))
        def again = signature(Mock(TypeMirror))

        when:
        def result = filter.withoutRepetition([own(declared), own(again)])

        then:
        1 * signatures.groups([declared, again]) >> [[declared, again]]
        1 * signatures.satisfyingAll([declared, again]) >> Optional.of(again)
        0 * _

        expect:
        result*.method == [again]
    }

    def 'declarations that no one satisfies all stay'() {
        def declared = signature(Mock(TypeMirror))
        def again = signature(Mock(TypeMirror))

        when:
        def result = filter.withoutRepetition([own(declared), own(again)])

        then:
        1 * signatures.groups([declared, again]) >> [[declared, again]]
        1 * signatures.satisfyingAll([declared, again]) >> Optional.empty()
        0 * _

        expect:
        result*.method == [declared, again]
    }

    def 'the methods of each receiver are grouped on their own'() {
        def mine = signature(Mock(TypeMirror))
        def first = signature(Mock(TypeMirror))

        when:
        def result = filter.withoutRepetition([own(mine), used('first', [PUBLIC], true, first)])

        then:
        1 * signatures.groups([mine]) >> [[mine]]
        1 * signatures.groups([first]) >> [[first]]
        1 * signatures.satisfyingAll([mine]) >> Optional.of(mine)
        1 * signatures.satisfyingAll([first]) >> Optional.of(first)
        0 * _

        expect:
        result*.method == [mine, first]
    }

    def 'the unusable methods are the methods that the generated class cannot call, each one time'() {
        def hidden = signature(Mock(TypeMirror))
        def open = signature(Mock(TypeMirror))
        def descriptor = used('helper', [PRIVATE], true, hidden)

        expect:
        filter.unusable([descriptor, descriptor, used('helper', [PUBLIC], true, open)]) == [hidden]
    }

    def 'the implemented methods are the methods with a body, also if they cannot be called'() {
        def open = signature(Mock(TypeMirror))
        def hidden = signature(Mock(TypeMirror))
        def descriptors = [
                used('helper', [PUBLIC], true, open),
                used('helper', [PRIVATE], true, hidden),
                used('helper', [PUBLIC, ABSTRACT], true, signature(Mock(TypeMirror))),
                candidate(METHOD, 1, true, Mock(TypeMirror), signature(Mock(TypeMirror))),
                candidate(CONSTRUCTOR, 1, false, Mock(TypeMirror), signature(Mock(TypeMirror)))]

        expect:
        filter.implemented(descriptors) == [open, hidden]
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
