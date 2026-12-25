package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactor.test.Goals
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link JustOrEmpty}: an Optional or a value that can be null gives a Mono or a Flux. */
@Tag('unit')
class JustOrEmptySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror wanted = Mock(name: 'wanted')
    TypeMirror inner = Mock(name: 'inner')
    TypeMirror item = Mock(name: 'item')
    TypeMirror declared = Mock(name: 'declared')

    def 'an Optional source gives a Mono with justOrEmpty'() {
        def target = TypeUse.nonNull(wanted, TypeUse.nonNull(item))
        def source = TypeUse.nonNull(inner)

        when:
        def rules = new JustOrEmpty().rules(Goals.demanding(target, source), ctx).toList()
        def rendered = rules[0].codegen.render(input())

        then:
        1 * ctx.isType(wanted, Reactors.MONO) >> true
        1 * ctx.isOptional(inner) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> element
        1 * ctx.declaredType(element, item) >> declared
        0 * _

        expect:
        rules*.label == ['justOrEmpty']
        rules*.weight == [Weights.CONTAINER]
        rules[0].premises == [Premise.from(TypeUse.nonNull(declared, TypeUse.nonNull(item)))]
        rendered.toString() == 'reactor.core.publisher.Mono.justOrEmpty(x)'
    }

    def 'a source that is always present gives no justOrEmpty of an Optional'() {
        when:
        def rules = new JustOrEmpty().fromOptional(
                Goals.demanding(TypeUse.nonNull(wanted, TypeUse.nonNull(item)), TypeUse.nonNull(inner)), ctx).toList()

        then:
        1 * ctx.isOptional(inner) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a nullable source gives the value that can be null to justOrEmpty'() {
        def target = TypeUse.nonNull(wanted, TypeUse.nonNull(item))

        when:
        def rules = new JustOrEmpty()
                .fromNullable(Goals.demanding(target, TypeUse.nullable(item)), '$T.justOrEmpty($L)', ctx).toList()

        then:
        1 * ctx.isOptional(item) >> false
        _ * ctx.isSameType(item, item) >> true
        0 * _

        expect:
        rules*.label == ['justOrEmpty']
        rules*.weight == [Weights.CONTAINER + Weights.TIE_BREAK]
        rules[0].premises == [Premise.from(TypeUse.nullable(item))]
    }

    def 'no justOrEmpty without a nullable source, for an element, or for a Mono of an Optional'() {
        def target = TypeUse.nonNull(wanted, TypeUse.nonNull(item))
        def strategy = new JustOrEmpty()

        when:
        def present = strategy.fromNullable(Goals.demanding(target, TypeUse.nonNull(item)), '', ctx).toList()
        def element = strategy.fromNullable(Goals.demanding(target, TypeUse.nullable(item), true), '', ctx).toList()
        def optional = strategy.fromNullable(Goals.demanding(target, TypeUse.nullable(item)), '', ctx).toList()

        then:
        1 * ctx.isOptional(item) >> true
        0 * _

        expect:
        present.empty
        element.empty
        optional.empty
    }

    def 'a Flux target takes justOrEmpty and then a Flux'() {
        def target = TypeUse.nonNull(wanted, TypeUse.nonNull(item))

        when:
        def rules = new JustOrEmpty().rules(Goals.demanding(target, TypeUse.nullable(item)), ctx).toList()
        def rendered = CodeBlock.of('$L\n', rules[0].codegen.render(input()))

        then:
        1 * ctx.isType(wanted, Reactors.MONO) >> false
        1 * ctx.isType(wanted, Reactors.FLUX) >> true
        1 * ctx.isOptional(item) >> false
        _ * ctx.isSameType(item, item) >> true
        0 * _

        expect:
        rendered.toString() == 'reactor.core.publisher.Mono.justOrEmpty(x).flux()\n'
    }

    def 'a goal that is no Mono and no Flux gets no rule'() {
        when:
        def rules = new JustOrEmpty().rules(Goals.demanding(TypeUse.nonNull(wanted)), ctx).toList()

        then:
        1 * ctx.isType(wanted, Reactors.MONO) >> false
        1 * ctx.isType(wanted, Reactors.FLUX) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a source that is a subtype of the element weighs one step more'() {
        def element = TypeUse.nonNull(item)
        def source = TypeUse.nullable(inner)

        when:
        def rules = new JustOrEmpty()
                .fromNullable(Goals.demanding(TypeUse.nonNull(wanted, element), source), '', ctx).toList()

        then:
        1 * ctx.isOptional(item) >> false
        2 * ctx.isSameType(inner, item) >> false
        2 * ctx.fits(TypeUse.nonNull(inner), element) >> true
        2 * ctx.isArray(inner) >> false
        2 * ctx.isIterable(inner) >> false
        2 * ctx.isOptional(inner) >> false
        2 * ctx.isStream(inner) >> false
        2 * ctx.isAssignableToNamed(inner, 'java.util.Map') >> false
        0 * _

        expect:
        rules*.weight == [Weights.CONTAINER + Weights.TIE_BREAK + Weights.STEP]
    }

    def 'a container is no single value of a type that hides its elements'() {
        def element = TypeUse.nonNull(item)

        when:
        def rules = new JustOrEmpty()
                .fromNullable(Goals.demanding(TypeUse.nonNull(wanted, element), TypeUse.nullable(inner)), '', ctx)
                .toList()

        then:
        1 * ctx.isOptional(item) >> false
        1 * ctx.isSameType(inner, item) >> false
        1 * ctx.fits(TypeUse.nonNull(inner), element) >> true
        1 * ctx.isArray(inner) >> true
        0 * _

        expect:
        rules.empty
    }

    private static IncomingValues input() {
        [single: { -> CodeBlock.of('x') }] as IncomingValues
    }
}
