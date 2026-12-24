package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.assembly.DirectAssign
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import java.lang.reflect.InvocationTargetException
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link ContainerCopy} and the types of {@link ContainerCopies}, for which {@link DirectAssign} makes no offer. */
@Tag('unit')
class ContainerCopySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()
    TypeMirror element = Mock()

    def 'a #name target gets a copy of a source that is not null'() {
        TypeElement typeElement = Mock()

        when:
        def specs = new ContainerCopy()
                .expand(Demands.demanding(TypeUse.nullable(type, TypeUse.nullable(element))), ctx)*.spec

        then:
        2 * ctx.isArray(type) >> false
        1 * ctx.asTypeElement(type) >> Optional.of(typeElement)
        1 * typeElement.qualifiedName >> nameOf(name)
        0 * _

        expect:
        specs.size() == 1
        def copied = TypeUse.nonNull(type, TypeUse.nullable(element))
        verifyAll(specs[0]) {
            label == 'copy'
            weight == Weights.COPY
            !partial
            childScope.empty
            ports == [Port.byTypeOrDecline('container', copied)]
            output == copied
        }
        specs[0].codegen.render(single()).toString() == code

        where:
        name                   | code
        'java.util.List'       | 'new java.util.ArrayList<>(s)'
        'java.util.Collection' | 'new java.util.ArrayList<>(s)'
        'java.util.Set'        | 'new java.util.LinkedHashSet<>(s)'
        'java.util.Map'        | 'new java.util.LinkedHashMap<>(s)'
    }

    def 'an array target gets a clone'() {
        when:
        def specs = new ContainerCopy().expand(Demands.forTarget(type), ctx)*.spec

        then:
        2 * ctx.isArray(type) >> true
        0 * _

        expect:
        CodeBlock.of('$L\n', specs[0].codegen.render(single())).toString() == 's.clone()\n'
    }

    def 'an array of a subtype gets no clone, because the clone would keep the type of the source'() {
        def demanded = TypeUse.nonNull(type, TypeUse.nonNull(element))
        def source = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def offers = new ContainerCopy().expand(Demands.demanding(demanded, source), ctx).toList()

        then:
        1 * ctx.isArray(type) >> true
        1 * ctx.isSameType(source.type, type) >> false
        1 * ctx.fits(source, demanded) >> true
        0 * _

        expect:
        offers.empty
    }

    def 'a collection of a subtype gets a copy, because the copy has its own class'() {
        TypeElement typeElement = Mock()
        def demanded = TypeUse.nonNull(type, TypeUse.nonNull(element))
        def source = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nonNull(element))

        when:
        def offers = new ContainerCopy().expand(Demands.demanding(demanded, source), ctx).toList()

        then:
        2 * ctx.isArray(type) >> false
        1 * ctx.asTypeElement(type) >> Optional.of(typeElement)
        1 * typeElement.qualifiedName >> nameOf('java.util.List')
        0 * _

        expect:
        offers.size() == 1
    }

    def 'a #name target gets no copy, and the source itself instead'() {
        TypeElement typeElement = Mock()
        def demand = Demands.forTarget(type)

        when:
        def copies = new ContainerCopy().expand(demand, ctx).toList()
        def assignments = new DirectAssign().expand(demand, ctx).toList()

        then:
        3 * ctx.isArray(type) >> false
        2 * ctx.asTypeElement(type) >> Optional.of(typeElement)
        2 * typeElement.qualifiedName >> nameOf(name)
        0 * _

        expect:
        copies.empty
        assignments.size() == 1

        where:
        name << ['java.util.Optional', 'java.util.stream.Stream', 'java.util.ArrayList', 'java.lang.String']
    }

    def 'a type that is no class gets no copy'() {
        when:
        def copies = new ContainerCopy().expand(Demands.forTarget(type), ctx).toList()

        then:
        2 * ctx.isArray(type) >> false
        1 * ctx.asTypeElement(type) >> Optional.empty()
        0 * _

        expect:
        copies.empty
    }

    def 'the source itself is no offer for a container that percolate copies'() {
        when:
        def assignments = new DirectAssign().expand(Demands.forTarget(type), ctx).toList()

        then:
        1 * ctx.isArray(type) >> true
        0 * _

        expect:
        assignments.empty
    }

    def 'the holder refuses instantiation'() {
        def constructor = ContainerCopies.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }

    private static IncomingValues single() {
        [single: { -> CodeBlock.of('s') }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
