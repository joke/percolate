package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import javax.lang.model.element.Name
import io.github.joke.percolate.builtins.test.Rendering
import io.github.joke.percolate.spi.code.Codegen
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

    def 'it is the container of java.util.Set'() {
        expect:
        set.typeName() == 'java.util.Set'
    }

    def 'it collects into a LinkedHashSet'() {
        when:
        def closed = set.close('java.util.stream.Stream', of(TypeUse.nonNull(type)), ctx).get().render(Rendering.of('s'))

        then:
        1 * ctx.kind(TypeUse.nonNull(type)) >> TypeKind.DECLARED
        1 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        CodeBlock.of('$L\n', closed).toString().replaceAll(/\n\s*/, '') ==
                's.<java.util.Set<p.T>>collect(java.util.LinkedHashSet::new, java.util.Set::add, java.util.Set::addAll)'
    }

    def 'one value becomes a new LinkedHashSet with that element'() {
        when:
        def code = set.wrap(of(TypeUse.nonNull(type)), ctx).render(Rendering.of('x'))

        then:
        0 * _

        expect:
        code.toString() == 'new java.util.LinkedHashSet<>(java.util.Collections.singleton(x))'
    }

    def 'a copy is a LinkedHashSet'() {
        expect:
        Rendering.text(set.copy(of(TypeUse.nonNull(type)), ctx).get(), Rendering.of('x')) == 'new java.util.LinkedHashSet<>(x)'
    }

    def 'a wrapper and a copy with a diamond take their type from the place'() {
        def target = of(TypeUse.nonNull(type))

        expect:
        set.wrap(target, ctx).form() == Codegen.Form.INFERRED
        set.copy(target, ctx).get().form() == Codegen.Form.INFERRED
    }

    def 'each operation gives a set that refuses a change to a target that is marked as unmodifiable'() {
        TypeElement declaration = Mock()
        Name name = Mock()
        TypeMirror collection = Mock()
        def target = TypeUse.nonNull(collection, TypeUse.nonNull(type)).withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def copy = set.copy(target, ctx)
        def copied = copy.map { it.render(Rendering.of('x')) }
        def wrapped = set.wrap(target, ctx).render(Rendering.of('x'))
        def closed = set.close('java.util.stream.Stream', target, ctx).map { it.render(Rendering.of('s')) }

        then:
        4 * ctx.asTypeElement { it.type.is(collection) } >> Optional.of(declaration)
        4 * declaration.qualifiedName >> name
        4 * name.toString() >> 'java.util.Set'
        4 * ctx.kind(TypeUse.nonNull(type)) >> TypeKind.DECLARED
        4 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        copy.get().form() == Codegen.Form.EXPRESSION
        copied.get().toString() == 'java.util.Collections.<p.T>unmodifiableSet(new java.util.LinkedHashSet<>(x))'
        wrapped.toString() == 'java.util.Collections.<p.T>singleton(x)'
        closed.map { CodeBlock.of('$L\n', it).toString() }.get().startsWith('java.util.Collections.<p.T>unmodifiableSet(s')
    }

    private TypeUse of(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
