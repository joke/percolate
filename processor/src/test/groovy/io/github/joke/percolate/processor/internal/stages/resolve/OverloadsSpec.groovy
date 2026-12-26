package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.ThisReceiver
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types
import java.util.stream.Stream

/** Which type of a property that accepts more than one takes the source. */
@Tag('unit')
class OverloadsSpec extends Specification {

    ResolveCtx ctx = Mock()
    Types types = Mock()
    Overloads overloads = new Overloads()
    TypeMirror source = Mock(name: 'source')
    TypeMirror first = Mock(name: 'first')
    TypeMirror second = Mock(name: 'second')
    TypeMirror value = Mock(name: 'value')

    def 'the type of the source wins, then its value, a supertype of it and a type that Java assigns to'() {
        Overloads spied = Spy()
        def candidates = [TypeUse.nonNull(first), TypeUse.nonNull(second)]
        def sources = [TypeUse.nonNull(source)]
        def values = [TypeUse.nonNull(value)]

        when:
        def selected = spied.select(candidates, sources, values, ctx)

        then:
        _ * ctx.isSameType(source, first) >> false
        _ * ctx.isSameType(source, second) >> declared
        _ * ctx.isSameType(value, first) >> peeled
        _ * ctx.isSameType(value, second) >> false
        _ * ctx.types() >> types
        _ * types.isSubtype(value, first) >> false
        _ * types.isSubtype(value, second) >> subtype
        _ * ctx.isAssignable(value, first) >> assignable
        _ * ctx.isAssignable(value, second) >> false
        _ * spied.mostSpecific({ it.size() <= 1 }, ctx) >> { List found, ResolveCtx c -> found }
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

    def 'else the candidates that a method gives from the source or its value are left'() {
        Overloads spied = Spy()
        def candidates = [TypeUse.nonNull(first), TypeUse.nonNull(second)]
        def sources = [TypeUse.nonNull(source)]
        def values = [TypeUse.nonNull(value)]

        when:
        def selected = spied.select(candidates, sources, values, ctx)

        then:
        1 * spied.matching(candidates, sources) { it != null } >> []
        2 * spied.matching(candidates, values) { it != null } >> []
        1 * spied.matching(candidates, values) { it != null } >> []
        4 * spied.mostSpecific([], ctx) >> []
        1 * spied.matching(candidates, sources + values) { it != null } >> { callRealMethod() }
        1 * spied.converts(source, first, ctx) >> false
        1 * spied.converts(value, first, ctx) >> false
        1 * spied.converts(source, second, ctx) >> false
        1 * spied.converts(value, second, ctx) >> true
        1 * spied._
        0 * _

        expect:
        selected*.type == [second]
    }

    def 'a candidate matches if one of the sources fits it'() {
        def candidates = [TypeUse.nonNull(first), TypeUse.nonNull(second)]

        expect:
        overloads.matching(candidates, [TypeUse.nonNull(source)]) { from, to -> to.is(second) }*.type == [second]
        overloads.matching(candidates, []) { from, to -> true } == []
    }

    def 'the most specific candidates are those with no more specific one'() {
        def general = TypeUse.nonNull(first)
        def special = TypeUse.nonNull(second)
        Overloads spied = Spy()

        when:
        def found = spied.mostSpecific([general, special], ctx)

        then:
        _ * spied.isMoreSpecific(first, first, ctx) >> false
        _ * spied.isMoreSpecific(second, first, ctx) >> true
        _ * spied.isMoreSpecific(first, second, ctx) >> false
        _ * spied.isMoreSpecific(second, second, ctx) >> false
        1 * spied._
        0 * _

        expect:
        found == [special]
    }

    def 'a type is more specific than a different type of which it is a subtype'() {
        when:
        def found = overloads.isMoreSpecific(first, second, ctx)

        then:
        1 * ctx.isSameType(first, second) >> same
        (same ? 0 : 1) * ctx.types() >> types
        (same ? 0 : 1) * types.isSubtype(first, second) >> subtype
        0 * _

        expect:
        found == expected

        where:
        same  | subtype | expected
        true  | true    | false
        false | true    | true
        false | false   | false
    }

    def 'a method converts if it gives the candidate and takes the source'() {
        CallableMethods methods = Mock()
        def method = new MethodCandidate(
                new ResolvedMethod(Mock(ExecutableElement), second, [first], []), ThisReceiver.INSTANCE)

        when:
        def found = overloads.converts(source, second, ctx)

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(second) >> Stream.of(method)
        1 * ctx.isAssignable(source, first) >> takes
        0 * _

        expect:
        found == takes

        where:
        takes << [true, false]
    }

    def 'without callable methods nothing converts'() {
        expect:
        !overloads.converts(source, second, ctx)
    }
}
