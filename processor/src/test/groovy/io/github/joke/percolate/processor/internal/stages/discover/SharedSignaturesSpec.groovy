package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.processor.nullability.NullnessRelation
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types

/**
 * The declarations of one method, and the one of them that satisfies all.
 */
@Tag('unit')
class SharedSignaturesSpec extends Specification {

    Types types = Mock()
    NullabilityResolver nullness = Mock()
    NullnessRelation relation = Mock()
    SharedSignatures signatures = Spy(constructorArgs: [types, nullness, relation])

    TypeMirror result = Mock()
    TypeMirror parameter = Mock()

    def 'methods with one name and one list of parameter types are one method: #same'() {
        def first = named('map', parameter)
        def second = named(name, parameter)

        when:
        def actual = signatures.isSame(first, second)

        then:
        1 * signatures._
        typeAsked * types.isSameType(parameter, parameter) >> sameType
        0 * _

        expect:
        actual == same

        where:
        name    | sameType | typeAsked | same
        'map'   | true     | 1         | true
        'map'   | false    | 1         | false
        'other' | true     | 0         | false
    }

    def 'a method with a different number of parameters is a different method'() {
        expect:
        !signatures.isSame(named('map', parameter), named('map'))
    }

    def 'the methods are grouped in the order of their first declaration'() {
        def first = method('a')
        def second = method('b')
        def third = method('c')

        when:
        def groups = signatures.groups([first, second, third])

        then:
        1 * signatures.isSame(first, second) >> false
        1 * signatures.isSame(first, third) >> true
        1 * signatures._
        0 * _

        expect:
        groups == [[first, third], [second]]
    }

    def 'of the declarations that satisfy all, the one of the first declaring type is taken'() {
        Element alpha = Mock()
        Element beta = Mock()
        def first = method('a')
        def second = method('b')

        when:
        def chosen = signatures.satisfyingAll([second, first])

        then:
        _ * first.method.enclosingElement >> alpha
        _ * second.method.enclosingElement >> beta
        _ * alpha.toString() >> 'Alpha'
        _ * beta.toString() >> 'Beta'
        1 * signatures.satisfies(first, second) >> true
        1 * signatures.satisfies(first, first) >> true
        1 * signatures._
        0 * _

        expect:
        chosen == Optional.of(first)
    }

    def 'a declaration satisfies itself, and another with a fitting result that takes all: #expected'() {
        def candidate = method('a')
        def other = method('b')

        when:
        def actual = signatures.satisfies(candidate, other)

        then:
        1 * signatures.hasFittingResult(candidate, other) >> fits
        taken * signatures.takesAllOf(candidate, other) >> takes
        1 * signatures._
        0 * _

        expect:
        actual == expected

        where:
        fits  | taken | takes | expected
        false | 0     | false | false
        true  | 1     | false | false
        true  | 1     | true  | true
    }

    def 'a declaration satisfies itself without a question'() {
        def method = method('a')

        expect:
        signatures.satisfies(method, method)
    }

    def 'the result fits by type and nullness: #expected'() {
        def candidate = new ResolvedMethod(Mock(ExecutableElement), result, [], [])
        def other = new ResolvedMethod(Mock(ExecutableElement), parameter, [], [])
        def mine = TypeUse.nonNull(result)
        def theirs = TypeUse.nonNull(parameter)

        when:
        def actual = signatures.hasFittingResult(candidate, other)

        then:
        1 * types.isAssignable(result, parameter) >> assignable
        asked * nullness.resolve(result, candidate.method) >> mine
        asked * nullness.resolve(parameter, other.method) >> theirs
        asked * relation.fits(mine, theirs) >> fits
        asked * signatures.result(candidate) >> { callRealMethod() }
        asked * signatures.use(result, candidate) >> { callRealMethod() }
        asked * signatures.result(other) >> { callRealMethod() }
        asked * signatures.use(parameter, other) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        actual == expected

        where:
        assignable | asked | fits  | expected
        false      | 0     | false | false
        true       | 1     | false | false
        true       | 1     | true  | true
    }

    def 'a declaration takes all values of another if each parameter of the other fits its own'() {
        VariableElement mine = Mock()
        VariableElement theirs = Mock()
        ExecutableElement candidateElement = Mock()
        ExecutableElement otherElement = Mock()
        def candidate = new ResolvedMethod(candidateElement, result, [parameter], [])
        def other = new ResolvedMethod(otherElement, result, [parameter], [])
        def nullable = new TypeUse(parameter, Nullability.NULLABLE, [])
        def nonNull = TypeUse.nonNull(parameter)

        when:
        def actual = signatures.takesAllOf(candidate, other)

        then:
        1 * candidateElement.parameters >> [mine]
        1 * otherElement.parameters >> [theirs]
        1 * nullness.resolve(parameter, theirs) >> nullable
        1 * nullness.resolve(parameter, mine) >> nonNull
        1 * relation.fits(nullable, nonNull) >> false
        1 * signatures.parameter(candidate, 0) >> { callRealMethod() }
        1 * signatures.parameter(other, 0) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        !actual
    }

    private ResolvedMethod method(final String name) {
        ExecutableElement element = Mock(name: name)
        new ResolvedMethod(element, result, [], [])
    }

    private ResolvedMethod named(final String name, final TypeMirror... parameters) {
        Name simple = Stub()
        simple.toString() >> name
        ExecutableElement element = Stub()
        element.simpleName >> simple
        new ResolvedMethod(element, result, parameters.toList(), [])
    }
}
