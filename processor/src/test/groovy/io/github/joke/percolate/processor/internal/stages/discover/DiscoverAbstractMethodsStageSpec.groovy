package io.github.joke.percolate.processor.internal.stages.discover

import javax.lang.model.type.TypeMirror
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement

/**
 * {@link DiscoverAbstractMethodsStage} glue, unit-tested mock-only: the stage reads the mapper type's members through
 * the {@link AbstractMethodReader} and reduces them to a {@code MapperShape} of the {@link AbstractMethodFilter}'s
 * kept methods, installing it on the context. The collaborators are mocked; every {@code AbstractMethodDescriptor} and
 * {@code ExecutableElement} is an opaque, never-stubbed token. The reader's javac member enumeration and the filter's
 * keep/drop logic are covered by their own specs and the compile-based feature-e2e layer — no javac substrate here.
 */
@Tag('unit')
class DiscoverAbstractMethodsStageSpec extends Specification {

    AbstractMethodReader reader = Mock()
    AbstractMethodFilter filter = Mock()
    SharedSignatures signatures = Mock()
    DiscoverAbstractMethodsStage stage = new DiscoverAbstractMethodsStage(reader, filter, signatures)

    def 'apply reduces the type members to a shape of the filter-kept abstract methods'() {
        TypeElement mapperType = Mock()
        def kept = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        AbstractMethodDescriptor descriptor = Mock()
        MapperContext ctx = Mock()

        when:
        def shape = stage.apply(ctx)

        then:
        1 * ctx.mapperType >> mapperType
        1 * reader.readMethods(mapperType) >> [descriptor]
        1 * filter.abstractMethods([descriptor]) >> [kept]
        1 * signatures.groups([kept]) >> [[kept]]
        1 * signatures.satisfyingAll([kept]) >> Optional.of(kept)
        0 * _

        expect:
        shape.type.is(mapperType)
        shape.abstractMethods == [kept]
    }

    def 'run installs the discovered shape on the context'() {
        TypeElement mapperType = Mock()
        def kept = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        AbstractMethodDescriptor descriptor = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        stage.run(ctx)

        then:
        1 * reader.readMethods(mapperType) >> [descriptor]
        1 * filter.abstractMethods([descriptor]) >> [kept]
        1 * signatures.groups([kept]) >> [[kept]]
        1 * signatures.satisfyingAll([kept]) >> Optional.of(kept)
        0 * _

        expect:
        ctx.shape != null
        ctx.shape.type.is(mapperType)
        ctx.shape.abstractMethods == [kept]
    }

    def 'declarations that no one satisfies are an error at the mapper'() {
        ExecutableElement method = Mock()
        def declared = new ResolvedMethod(method, Mock(TypeMirror), [], [])
        def again = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        MapperContext ctx = Mock()

        when:
        def chosen = stage.declarationOf(ctx, [declared, again])

        then:
        1 * signatures.satisfyingAll([declared, again]) >> Optional.empty()
        1 * method.toString() >> 'map()'
        1 * ctx.report({ Diagnostic diagnostic ->
            diagnostic.permanent && diagnostic.message.startsWith("'map()' is declared by two supertypes")
        })
        0 * _

        expect:
        chosen == declared
    }
}
