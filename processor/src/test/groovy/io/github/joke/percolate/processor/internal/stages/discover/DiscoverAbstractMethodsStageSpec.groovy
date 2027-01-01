package io.github.joke.percolate.processor.internal.stages.discover

import javax.lang.model.type.TypeMirror
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.TypeParameterElement
import javax.lang.model.type.TypeKind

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
        ExecutableElement element = Mock()
        TypeMirror returnType = Mock()
        def kept = new ResolvedMethod(element, returnType, [], [])
        AbstractMethodDescriptor descriptor = Mock()
        MapperContext ctx = Mock()

        when:
        def shape = stage.apply(ctx)

        then:
        1 * ctx.mapperType >> mapperType
        1 * mapperType.typeParameters >> []
        1 * reader.readMethods(mapperType) >> [descriptor]
        1 * filter.abstractMethods([descriptor]) >> [kept]
        1 * signatures.groups([kept]) >> [[kept]]
        1 * signatures.haveEqualDirectives(ctx, [kept]) >> true
        1 * signatures.haveEqualMarks([kept]) >> true
        1 * signatures.satisfyingAll([kept]) >> Optional.of(kept)
        1 * element.typeParameters >> []
        1 * returnType.kind >> TypeKind.DECLARED
        0 * _

        expect:
        shape.type.is(mapperType)
        shape.abstractMethods == [kept]
    }

    def 'run installs the discovered shape on the context'() {
        TypeElement mapperType = Mock()
        ExecutableElement element = Mock()
        TypeMirror returnType = Mock()
        def kept = new ResolvedMethod(element, returnType, [], [])
        AbstractMethodDescriptor descriptor = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        stage.run(ctx)

        then:
        1 * mapperType.typeParameters >> []
        1 * reader.readMethods(mapperType) >> [descriptor]
        1 * filter.abstractMethods([descriptor]) >> [kept]
        1 * signatures.groups([kept]) >> [[kept]]
        1 * signatures.haveEqualDirectives(ctx, [kept]) >> true
        1 * signatures.haveEqualMarks([kept]) >> true
        1 * signatures.satisfyingAll([kept]) >> Optional.of(kept)
        1 * element.typeParameters >> []
        1 * returnType.kind >> TypeKind.DECLARED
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
        1 * signatures.haveEqualDirectives(ctx, [declared, again]) >> true
        1 * signatures.haveEqualMarks([declared, again]) >> true
        1 * signatures.satisfyingAll([declared, again]) >> Optional.empty()
        1 * method.toString() >> 'map()'
        1 * ctx.report { Diagnostic diagnostic ->
            verifyAll(diagnostic) {
                permanent
                message.startsWith("'map()' is declared by two supertypes with different nullness or checked")
            }
        }
        0 * _

        expect:
        chosen == declared
    }

    def 'declarations with different mapping declarations are an error at the mapper'() {
        ExecutableElement method = Mock()
        def declared = new ResolvedMethod(method, Mock(TypeMirror), [], [])
        def again = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        MapperContext ctx = Mock()

        when:
        def chosen = stage.declarationOf(ctx, [declared, again])

        then:
        1 * signatures.haveEqualDirectives(ctx, [declared, again]) >> false
        1 * method.toString() >> 'map()'
        1 * ctx.report { Diagnostic diagnostic ->
            verifyAll(diagnostic) {
                permanent
                message.startsWith("'map()' is declared by two supertypes with different mapping declarations")
            }
        }
        0 * _

        expect:
        chosen == declared
    }

    def 'declarations with different marks for modifiability are an error at the mapper'() {
        ExecutableElement method = Mock()
        def declared = new ResolvedMethod(method, Mock(TypeMirror), [], [])
        def again = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        MapperContext ctx = Mock()

        when:
        def chosen = stage.declarationOf(ctx, [declared, again])

        then:
        1 * signatures.haveEqualDirectives(ctx, [declared, again]) >> true
        1 * signatures.haveEqualMarks([declared, again]) >> false
        1 * method.toString() >> 'map()'
        1 * ctx.report { Diagnostic diagnostic ->
            verifyAll(diagnostic) {
                permanent
                message == "'map()' is declared by two supertypes with different marks for modifiability, such as " +
                        '@Unmodifiable. Declare the method in the mapper'
            }
        }
        0 * _

        expect:
        chosen == declared
    }

    def 'a mapper with type parameters has no method to implement'() {
        TypeElement mapperType = Mock()
        TypeParameterElement parameter = Mock()
        MapperContext ctx = Mock()

        when:
        def shape = stage.apply(ctx)

        then:
        1 * ctx.mapperType >> mapperType
        1 * mapperType.typeParameters >> [parameter]
        1 * ctx.report { Diagnostic diagnostic -> diagnostic.message.startsWith('a mapper cannot have type parameters') }
        0 * _

        expect:
        shape.abstractMethods.empty
    }

    def 'a method with #parameters type parameters that returns #kind is supported: #supported'() {
        ExecutableElement element = Mock()
        TypeMirror returnType = Mock()

        when:
        def reason = stage.unsupported(new ResolvedMethod(element, returnType, [], []))

        then:
        1 * element.typeParameters >> (1..<parameters + 1).collect { Mock(TypeParameterElement) }
        asked * returnType.kind >> kind
        0 * _

        expect:
        reason.empty == supported

        where:
        parameters | kind              | asked | supported
        0          | TypeKind.DECLARED | 1     | true
        0          | TypeKind.VOID     | 1     | false
        1          | TypeKind.DECLARED | 0     | false
    }

    def 'a method without support is reported and left out'() {
        ExecutableElement element = Mock()
        Name name = Mock()
        MapperContext ctx = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [], [])

        when:
        def supported = stage.isSupported(ctx, method)

        then:
        1 * element.typeParameters >> [Mock(TypeParameterElement)]
        1 * element.simpleName >> name
        1 * name.toString() >> 'copy'
        1 * ctx.report { Diagnostic diagnostic -> diagnostic.message.startsWith("'copy': a mapper method cannot") }
        0 * _

        expect:
        !supported
    }
}
