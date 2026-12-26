package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link MonoContainer}: the presence type Mono. */
@Tag('unit')
class MonoContainerSpec extends Specification {

    static final String MONO = 'reactor.core.publisher.Mono'

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    @Subject
    MonoContainer mono = new MonoContainer()

    def 'a Mono never emits null, and its functions take none'() {
        expect:
        mono.typeNames() == [MONO] as Set
        mono.contentNullness() == Nullability.NON_NULL
    }

    def 'it matches a Mono only: #matches'() {
        when:
        def result = mono.matches(type, ctx)

        then:
        1 * ctx.isType(type, MONO) >> matches
        0 * _

        expect:
        result == matches

        where:
        matches << [true, false]
    }

    def 'the declaration is the type of the classpath, if there is one'() {
        when:
        def result = mono.erasure(ctx)

        then:
        1 * ctx.typeElementNamed(MONO) >> found
        0 * _

        expect:
        result == Optional.ofNullable(found)

        where:
        found << [Mock(TypeElement), null]
    }

    def 'it wraps a value and a value that can be null'() {
        expect:
        mono.wrap(CodeBlock.of('x')).toString() == 'reactor.core.publisher.Mono.just(x)'
        mono.ofNullable(CodeBlock.of('x')).toString() == 'reactor.core.publisher.Mono.justOrEmpty(x)'
    }

    def 'it takes an Optional as it is'() {
        Presence other = Mock()

        when:
        def code = mono.adopt(other, CodeBlock.of('o'))

        then:
        1 * other.asOptional(CodeBlock.of('o')) >> Optional.of(CodeBlock.of('o'))
        0 * _

        expect:
        code.toString() == 'reactor.core.publisher.Mono.justOrEmpty(o)'
    }

    def 'an empty Mono gets the default without blocking'() {
        expect:
        CodeBlock.of('$L\n', mono.withDefault(CodeBlock.of('m'), CodeBlock.of('d')).get()).toString() ==
                'm.defaultIfEmpty(d)\n'
    }

    def 'of another presence type it takes the value or null'() {
        Presence other = Mock()

        when:
        def code = mono.adopt(other, CodeBlock.of('o'))

        then:
        1 * other.asOptional(CodeBlock.of('o')) >> Optional.empty()
        1 * other.valueOrNull(CodeBlock.of('o')) >> Optional.of(CodeBlock.of('o.get()'))
        0 * _

        expect:
        code.toString() == 'reactor.core.publisher.Mono.justOrEmpty(java.util.Optional.ofNullable(o.get()))'
    }
}
