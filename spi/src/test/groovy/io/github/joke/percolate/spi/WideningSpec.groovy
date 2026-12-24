package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.lang.reflect.InvocationTargetException

/** {@link Widening}: what a strategy asks if the source of its demand can be a subtype of the type that it needs. */
@Tag('unit')
class WideningSpec extends Specification {

    ResolveCtx ctx = Mock()
    ProduceDemand demand = Mock()
    TypeMirror sourceType = Mock()
    TypeMirror neededType = Mock()
    TypeUse needed = TypeUse.nullable(neededType)
    TypeUse source = TypeUse.nullable(sourceType)

    def 'a source is widened if it is a real subtype, also if it can be null: #widened'() {
        when:
        def answer = Widening.isWidened(demand, needed, ctx)

        then:
        1 * demand.source() >> Optional.of(source)
        1 * ctx.isSameType(sourceType, neededType) >> same
        asked * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(neededType)) >> fits
        0 * _

        expect:
        answer == widened

        where:
        same  | asked | fits  | widened
        true  | 0     | true  | false
        false | 1     | true  | true
        false | 1     | false | false
    }

    def 'a demand without a source widens nothing and costs nothing'() {
        when:
        def widened = Widening.isWidened(demand, needed, ctx)
        def weight = Widening.weight(demand, needed, ctx)

        then:
        2 * demand.source() >> Optional.empty()
        0 * _

        expect:
        !widened
        weight == Weights.NOOP
    }

    def 'a subtype costs one step'() {
        when:
        def weight = Widening.weight(demand, needed, ctx)

        then:
        2 * demand.source() >> Optional.of(source)
        1 * ctx.isSameType(sourceType, neededType) >> false
        1 * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(neededType)) >> true
        1 * ctx.isArray(sourceType) >> false
        1 * ctx.isIterable(sourceType) >> false
        1 * ctx.isOptional(sourceType) >> false
        1 * ctx.isStream(sourceType) >> false
        1 * ctx.isAssignableToNamed(sourceType, 'java.util.Map') >> false
        0 * _

        expect:
        weight == Weights.STEP
    }

    def 'a container that is widened costs more than each mapping of its elements'() {
        when:
        def weight = Widening.weight(demand, needed, ctx)
        def hides = Widening.hidesContainer(demand, needed, ctx)

        then:
        4 * demand.source() >> Optional.of(source)
        2 * ctx.isSameType(sourceType, neededType) >> false
        2 * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(neededType)) >> true
        2 * ctx.isArray(sourceType) >> true
        0 * _

        expect:
        weight == 10 * Weights.EXPENSIVE
        hides
    }

    def 'a source of the same type hides no container'() {
        when:
        def hides = Widening.hidesContainer(demand, needed, ctx)

        then:
        1 * demand.source() >> Optional.of(source)
        1 * ctx.isSameType(sourceType, neededType) >> true
        0 * _

        expect:
        !hides
    }

    def 'a subtype that is no container hides no container'() {
        when:
        def hides = Widening.hidesContainer(demand, needed, ctx)

        then:
        2 * demand.source() >> Optional.of(source)
        1 * ctx.isSameType(sourceType, neededType) >> false
        1 * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(neededType)) >> true
        1 * ctx.isArray(sourceType) >> false
        1 * ctx.isIterable(sourceType) >> false
        1 * ctx.isOptional(sourceType) >> false
        1 * ctx.isStream(sourceType) >> false
        1 * ctx.isAssignableToNamed(sourceType, 'java.util.Map') >> false
        0 * _

        expect:
        !hides
    }

    def 'a container is an array, an Iterable, an Optional, a Stream or a Map'() {
        when:
        def container = Widening.isContainer(source, ctx)

        then:
        1 * ctx.isArray(sourceType) >> answers[0]
        (0..1) * ctx.isIterable(sourceType) >> answers[1]
        (0..1) * ctx.isOptional(sourceType) >> answers[2]
        (0..1) * ctx.isStream(sourceType) >> answers[3]
        (0..1) * ctx.isAssignableToNamed(sourceType, 'java.util.Map') >> answers[4]
        0 * _

        expect:
        container == expected

        where:
        answers                             | expected
        [true, false, false, false, false]  | true
        [false, true, false, false, false]  | true
        [false, false, true, false, false]  | true
        [false, false, false, true, false]  | true
        [false, false, false, false, true]  | true
        [false, false, false, false, false] | false
    }

    def 'a supertype without arguments hides the parts of a source: #hides'() {
        when:
        def answer = Widening.hidesElements(demand, needed, ctx)
        def weight = Widening.hidingWeight(demand, needed, ctx)

        then:
        4 * demand.source() >> Optional.of(new TypeUse(sourceType, Nullability.NON_NULL, arguments))
        2 * ctx.isSameType(sourceType, neededType) >> false
        2 * ctx.fits(new TypeUse(sourceType, Nullability.NON_NULL, arguments), TypeUse.nonNull(neededType)) >> true
        asked * ctx.isArray(sourceType) >> array
        (0..2) * ctx.isIterable(sourceType) >> false
        (0..2) * ctx.isOptional(sourceType) >> false
        (0..2) * ctx.isStream(sourceType) >> false
        (0..2) * ctx.isAssignableToNamed(sourceType, 'java.util.Map') >> false
        0 * _

        expect:
        answer == hides
        weight == (hides ? 10 * Weights.EXPENSIVE : Weights.NOOP)

        where:
        arguments                                | asked | array | hides
        [TypeUse.nonNull(Mock(TypeMirror))]      | 0     | false | true
        []                                       | 2     | true  | true
        []                                       | 2     | false | false
    }

    def 'a source of the same type hides no elements'() {
        when:
        def hides = Widening.hidesElements(demand, needed, ctx)

        then:
        1 * demand.source() >> Optional.of(source)
        1 * ctx.isSameType(sourceType, neededType) >> true
        0 * _

        expect:
        !hides
    }

    def 'a supertype with arguments hides nothing'() {
        when:
        def hides = Widening.hidesElements(demand, TypeUse.nonNull(neededType, source), ctx)

        then:
        0 * _

        expect:
        !hides
    }

    def 'the holder refuses instantiation'() {
        def constructor = Widening.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }
}
