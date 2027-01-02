package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.internal.stages.expand.Specificity
import io.github.joke.percolate.spi.method.CallableMethods
import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.method.ThisReceiver
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** Which type of a property that accepts more than one takes the source. */
@Tag('unit')
class OverloadsSpec extends Specification {

    ResolveCtx ctx = Mock()
    Specificity specificity = Mock()
    Overloads overloads = new Overloads(specificity)
    TypeMirror source = Mock(name: 'source')
    TypeMirror first = Mock(name: 'first')
    TypeMirror second = Mock(name: 'second')
    TypeMirror value = Mock(name: 'value')
    TypeUse firstUse = TypeUse.nonNull(first)
    TypeUse secondUse = TypeUse.nonNull(second)
    TypeUse valueUse = TypeUse.nonNull(value)
    TypeUse sourceUse = TypeUse.nonNull(source)

    def 'the type of the source wins, then its value, a supertype of it and a type that Java assigns to'() {
        Overloads spied = Spy(constructorArgs: [specificity])
        def candidates = [firstUse, secondUse]
        def sources = [sourceUse]
        def values = [valueUse]

        when:
        def selected = spied.select(candidates, sources, values, ctx)

        then:
        _ * ctx.isSameType(sourceUse, firstUse) >> false
        _ * ctx.isSameType(sourceUse, secondUse) >> declared
        _ * ctx.isSameType(valueUse, firstUse) >> peeled
        _ * ctx.isSameType(valueUse, secondUse) >> false
        _ * specificity.isSubtype(valueUse, firstUse) >> false
        _ * specificity.isSubtype(valueUse, secondUse) >> subtype
        _ * ctx.isAssignableType(valueUse, firstUse) >> assignable
        _ * ctx.isAssignableType(valueUse, secondUse) >> false
        _ * specificity.mostSpecific({ it.size() <= 1 }, { it != null }, ctx) >> { args -> args[0] }
        _ * spied.matching(candidates, sources) { it != null } >> { callRealMethod() }
        _ * spied.matching(candidates, values) { it != null } >> { callRealMethod() }
        1 * spied._
        0 * _

        expect:
        selected*.type == [expected == 1 ? first : second]

        where:
        declared | peeled | subtype | assignable | expected
        true     | true   | false   | false      | 2
        false    | true   | true    | false      | 1
        false    | false  | true    | true       | 2
        false    | false  | false   | true       | 1
    }

    def 'the candidates of a tier compete by their type'() {
        def candidates = [firstUse]

        when:
        def found = overloads.select(candidates, [sourceUse], [], ctx)

        then:
        1 * ctx.isSameType(sourceUse, firstUse) >> true
        1 * specificity.mostSpecific(candidates, { it.apply(candidates[0]) == ['': firstUse] }, ctx) >> candidates
        0 * _

        expect:
        found == candidates
    }

    def 'else the candidates that a method gives from the source or its value are left'() {
        Overloads spied = Spy(constructorArgs: [specificity])
        def candidates = [firstUse, secondUse]
        def sources = [sourceUse]
        def values = [valueUse]

        when:
        def selected = spied.select(candidates, sources, values, ctx)

        then:
        1 * spied.matching(candidates, sources) { it != null } >> []
        2 * spied.matching(candidates, values) { it != null } >> []
        1 * spied.matching(candidates, values) { it != null } >> []
        4 * specificity.mostSpecific([], { it != null }, ctx) >> []
        1 * spied.matching(candidates, sources + values) { it != null } >> { callRealMethod() }
        1 * spied.converts(sourceUse, firstUse, ctx) >> false
        1 * spied.converts(valueUse, firstUse, ctx) >> false
        1 * spied.converts(sourceUse, secondUse, ctx) >> false
        1 * spied.converts(valueUse, secondUse, ctx) >> true
        1 * spied._
        0 * _

        expect:
        selected*.type == [second]
    }

    def 'a candidate matches if one of the sources fits it'() {
        def candidates = [firstUse, secondUse]

        expect:
        overloads.matching(candidates, [sourceUse]) { from, to -> to.type.is(second) }*.type == [second]
        overloads.matching(candidates, []) { from, to -> true } == []
    }

    def 'a method converts if it gives the candidate and takes the source'() {
        CallableMethods methods = Mock()
        def method = new MethodCandidate(
                new ResolvedMethod(Mock(ExecutableElement), second, [first], []), ThisReceiver.INSTANCE, [], TypeUse.nonNull(second),
                Optional.empty())

        when:
        def found = overloads.converts(sourceUse, secondUse, ctx)

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(secondUse) >> Stream.of(method)
        1 * ctx.isAssignableType(sourceUse) { it.type.is(first) } >> takes
        0 * _

        expect:
        found == takes

        where:
        takes << [true, false]
    }
}
