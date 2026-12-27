package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.Modifiability
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import javax.lang.model.element.Name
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

    def 'each operation gives a set that refuses a change to a target that is marked as unmodifiable'() {
        TypeElement declaration = Mock()
        Name name = Mock()
        TypeMirror collection = Mock()
        def target = TypeUse.nonNull(collection, TypeUse.nonNull(type)).withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def copied = set.copy(CodeBlock.of('x'), target, ctx)
        def wrapped = set.wrap(CodeBlock.of('x'), target, ctx)
        def closed = set.close('java.util.stream.Stream', CodeBlock.of('s'), target, ctx)

        then:
        3 * ctx.asTypeElement(collection) >> Optional.of(declaration)
        3 * declaration.qualifiedName >> name
        3 * name.toString() >> 'java.util.Set'
        4 * ctx.kind(type) >> TypeKind.DECLARED
        4 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        copied.get().toString() == 'java.util.Collections.<p.T>unmodifiableSet(new java.util.LinkedHashSet<>(x))'
        wrapped.toString() == 'java.util.Collections.<p.T>singleton(x)'
        closed.map { CodeBlock.of('$L\n', it).toString() }.get().startsWith('java.util.Collections.<p.T>unmodifiableSet(s')
    }

    private TypeUse of(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
