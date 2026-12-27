package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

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

    def 'it collects into a LinkedHashSet'() {
        when:
        def closed = set.close('java.util.stream.Stream', CodeBlock.of('s'), of(TypeUse.nonNull(type)), ctx).get()

        then:
        1 * ctx.kind(type) >> TypeKind.DECLARED
        1 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        CodeBlock.of('$L\n', closed).toString().replaceAll(/\n\s*/, '') ==
                's.<java.util.Set<p.T>>collect(java.util.LinkedHashSet::new, java.util.Set::add, java.util.Set::addAll)'
    }

    def 'one value becomes a new LinkedHashSet with that element'() {
        when:
        def code = set.wrap(CodeBlock.of('x'), of(TypeUse.nonNull(type)), ctx)

        then:
        0 * _

        expect:
        code.toString() == 'new java.util.LinkedHashSet<>(java.util.Collections.singleton(x))'
    }

    def 'a copy is a LinkedHashSet'() {
        expect:
        set.copy(CodeBlock.of('x'), of(TypeUse.nonNull(type)), ctx).get().toString() == 'new java.util.LinkedHashSet<>(x)'
    }

    private TypeUse of(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
