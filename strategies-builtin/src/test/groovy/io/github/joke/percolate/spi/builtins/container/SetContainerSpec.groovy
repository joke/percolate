package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.Nullability.NON_NULL
import static io.github.joke.percolate.spi.Nullability.NULLABLE

/** {@link SetContainer}: the sequence Set. */
@Tag('unit')
class SetContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    @Subject
    SetContainer set = new SetContainer()

    def 'it matches a Set only: #matches'() {
        when:
        def result = set.matches(type, ctx)

        then:
        1 * ctx.isSet(type) >> matches
        0 * _

        expect:
        result == matches

        where:
        matches << [true, false]
    }

    def 'the declaration is that of java.util.Set'() {
        TypeElement element = Mock()

        when:
        def result = set.erasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.Set') >> element
        0 * _

        expect:
        result == Optional.of(element)
    }

    def 'it collects into a Set and copies into a LinkedHashSet'() {
        def closed = set.close('java.util.stream.Stream', CodeBlock.of('s'), TypeUse.nonNull(type), ctx).get()

        expect:
        CodeBlock.of('$L\n', closed).toString() == 's.collect(java.util.stream.Collectors.toSet())\n'
        set.copy(CodeBlock.of('x')).get().toString() == 'new java.util.LinkedHashSet<>(x)'
    }

    def 'one value becomes a Set with that element: #name'() {
        when:
        def code = set.wrap(CodeBlock.of('x'), new TypeUse(type, nullness, []), ctx)

        then:
        (nullness == NON_NULL ? 1 : 0) * ctx.isArray(type) >> false
        0 * _

        expect:
        code.toString() == expected

        where:
        name       | nullness | expected
        'non-null' | NON_NULL | 'java.util.Set.of(x)'
        'nullable' | NULLABLE | 'java.util.Collections.singleton(x)'
    }
}
