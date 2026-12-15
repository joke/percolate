package io.github.joke.percolate.spi

import java.lang.reflect.InvocationTargetException
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.ArrayType
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link Containers} is a thin, source-compatible forwarder onto the {@link ResolveCtx} type-query seam (change
 * {@code type-query-seam}): its container-kind predicates delegate straight to {@code ctx}, unit-tested here
 * against a mocked {@link ResolveCtx} with opaque {@link TypeMirror} tokens. {@link Containers#isArray},
 * {@link Containers#isReferenceType}, {@link Containers#typeArgument} and {@link Containers#arrayComponentType}
 * never needed a compiler-backed {@code ResolveCtx} and are exercised directly over mocked
 * {@link TypeMirror}/{@link DeclaredType}/{@link ArrayType} tokens. No javac.
 */
@Tag('unit')
class ContainersSpec extends Specification {

    ResolveCtx ctx = Mock()

    def 'isOptional delegates to the seam'() {
        TypeMirror yes = Mock()
        TypeMirror no = Mock()

        when:
        def results = [Containers.isOptional(yes, ctx), Containers.isOptional(no, ctx)]

        then:
        1 * ctx.isOptional(yes) >> true
        1 * ctx.isOptional(no) >> false
        0 * _

        expect:
        results == [true, false]
    }

    def 'isList delegates to the seam'() {
        TypeMirror yes = Mock()
        TypeMirror no = Mock()

        when:
        def results = [Containers.isList(yes, ctx), Containers.isList(no, ctx)]

        then:
        1 * ctx.isList(yes) >> true
        1 * ctx.isList(no) >> false
        0 * _

        expect:
        results == [true, false]
    }

    def 'isSet delegates to the seam'() {
        TypeMirror yes = Mock()
        TypeMirror no = Mock()

        when:
        def results = [Containers.isSet(yes, ctx), Containers.isSet(no, ctx)]

        then:
        1 * ctx.isSet(yes) >> true
        1 * ctx.isSet(no) >> false
        0 * _

        expect:
        results == [true, false]
    }

    def 'isStream delegates to the seam'() {
        TypeMirror yes = Mock()
        TypeMirror no = Mock()

        when:
        def results = [Containers.isStream(yes, ctx), Containers.isStream(no, ctx)]

        then:
        1 * ctx.isStream(yes) >> true
        1 * ctx.isStream(no) >> false
        0 * _

        expect:
        results == [true, false]
    }

    def 'isCollection delegates to the seam'() {
        TypeMirror yes = Mock()
        TypeMirror no = Mock()

        when:
        def results = [Containers.isCollection(yes, ctx), Containers.isCollection(no, ctx)]

        then:
        1 * ctx.isCollection(yes) >> true
        1 * ctx.isCollection(no) >> false
        0 * _

        expect:
        results == [true, false]
    }

    def 'isIterable delegates to the seam'() {
        TypeMirror yes = Mock()
        TypeMirror no = Mock()

        when:
        def results = [Containers.isIterable(yes, ctx), Containers.isIterable(no, ctx)]

        then:
        1 * ctx.isIterable(yes) >> true
        1 * ctx.isIterable(no) >> false
        0 * _

        expect:
        results == [true, false]
    }

    def 'isArray recognises array types and rejects others, with no ResolveCtx involved'() {
        TypeMirror array = Mock()
        TypeMirror notArray = Mock()

        when:
        def results = [Containers.isArray(array), Containers.isArray(notArray)]

        then:
        1 * array.kind >> TypeKind.ARRAY
        1 * notArray.kind >> TypeKind.DECLARED
        0 * _

        expect:
        results == [true, false]
    }

    def 'isReferenceType accepts declared/array/type-variable kinds and rejects primitives'() {
        TypeMirror type = Mock()

        when:
        def result = Containers.isReferenceType(type)

        then:
        1 * type.kind >> kind
        0 * _

        expect:
        result == expected

        where:
        kind              || expected
        TypeKind.DECLARED || true
        TypeKind.ARRAY    || true
        TypeKind.TYPEVAR  || true
        TypeKind.INT      || false
    }

    def 'typeArgument returns the requested generic type argument'() {
        TypeMirror first = Mock()
        TypeMirror second = Mock()
        DeclaredType declaredType = Mock()

        when:
        def results = [Containers.typeArgument(declaredType, 0), Containers.typeArgument(declaredType, 1)]

        then:
        2 * declaredType.kind >> TypeKind.DECLARED
        2 * declaredType.typeArguments >> [first, second]
        0 * _

        expect:
        results[0].is(first)
        results[1].is(second)
    }

    def 'typeArgument throws on non-declared types, naming the offending type'() {
        TypeMirror primitive = Mock()

        when:
        Containers.typeArgument(primitive, 0)

        then:
        1 * primitive.kind >> TypeKind.INT
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "Not a declared type: ${primitive}"
    }

    // The bound is exclusive, so `index == size` is the boundary that separates `>=` from `>`; asserting the message
    // distinguishes this refusal from the one List.get would raise a moment later on its own.
    def 'typeArgument throws on an index at or past the last type argument'() {
        TypeMirror component = Mock()
        DeclaredType declaredType = Mock()

        when:
        Containers.typeArgument(declaredType, index)

        then:
        1 * declaredType.kind >> TypeKind.DECLARED
        1 * declaredType.typeArguments >> [component]
        def error = thrown(IndexOutOfBoundsException)
        0 * _

        expect:
        error.message == "Index ${index} out of bounds for type arguments of ${declaredType}"

        where:
        index << [1, 5]
    }

    def 'typeArgument throws on a negative index'() {
        TypeMirror component = Mock()
        DeclaredType declaredType = Mock()

        when:
        Containers.typeArgument(declaredType, -1)

        then:
        1 * declaredType.kind >> TypeKind.DECLARED
        1 * declaredType.typeArguments >> [component]
        def error = thrown(IndexOutOfBoundsException)
        0 * _

        expect:
        error.message == "Index -1 out of bounds for type arguments of ${declaredType}"
    }

    def 'arrayComponentType returns the array element type'() {
        TypeMirror component = Mock()
        ArrayType arrayType = Mock()

        when:
        def result = Containers.arrayComponentType(arrayType)

        then:
        1 * arrayType.kind >> TypeKind.ARRAY
        1 * arrayType.componentType >> component
        0 * _

        expect:
        result.is(component)
    }

    def 'arrayComponentType throws on non-array types, naming the offending type'() {
        TypeMirror declared = Mock()

        when:
        Containers.arrayComponentType(declared)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "Not an array type: ${declared}"
    }

    // The @UtilityClass contract: Lombok generates a private constructor that refuses instantiation. Nothing in
    // production calls it, so it is exercised here — the holder is a namespace, and a stray `new Containers()` from a
    // future edit must keep failing rather than quietly producing an instance.
    def 'the holder refuses instantiation'() {
        def constructor = Containers.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }
}
