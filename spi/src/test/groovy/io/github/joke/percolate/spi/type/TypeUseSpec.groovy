package io.github.joke.percolate.spi.type

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.test.FakeType
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.AnnotationMirror
import javax.lang.model.element.ElementKind
import javax.lang.model.element.TypeElement
import javax.lang.model.element.TypeParameterElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.PrimitiveType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVariable
import javax.lang.model.type.WildcardType

import static io.github.joke.percolate.spi.type.Nullability.NON_NULL
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE
import static io.github.joke.percolate.spi.type.TypeUse.nonNull
import static io.github.joke.percolate.spi.type.TypeUse.nullable
import static io.github.joke.percolate.spi.test.FakeType.use

/**
 * {@link TypeUse}: a type, its nullness and the same value for each part, with an identity that contains each nullness
 * and no annotation. The text of an annotated compiler type contains the annotation, so each stand-in with an
 * annotation has it in its text too.
 */
@Tag('unit')
class TypeUseSpec extends Specification {

    static final TypeMirror STRING = FakeType.declared(named('java.lang.String'))
    static final TypeMirror ANNOTATED_STRING = standIn(DeclaredType, [
            asElement       : { -> named('java.lang.String') },
            getTypeArguments: { -> [] },
            getEnclosingType: { -> FakeType.marker(TypeKind.NONE) },
            toString        : { -> 'java.lang.@org.jspecify.annotations.Nullable String' }])
    static final TypeElement LIST = named('java.util.List')
    static final TypeMirror BOX = FakeType.declared(LIST, STRING)

    def 'nonNull and nullable hold the type, its nullness and its parts'() {
        def element = nullable(STRING)
        TypeMirror list = Mock()

        expect:
        verifyAll(nonNull(list, element)) {
            type.is(list)
            nullness == NON_NULL
            !nullable
            arguments == [element]
            argument(0).is(element)
        }
        nullable(list, element).nullness == NULLABLE
        nullable(list, element).nullable
    }

    def 'a use can be changed if nothing says something else'() {
        expect:
        use.modifiability == Modifiability.MODIFIABLE
        !use.unmodifiable

        where:
        use << [nonNull(STRING), nullable(STRING), new TypeUse(STRING, NON_NULL, [])]
    }

    def 'a mark stays when the nullness changes'() {
        def marked = new TypeUse(STRING, NON_NULL, [], mark)

        expect:
        marked.withNullness(NULLABLE).modifiability == mark
        marked.unmodifiable

        where:
        mark << [Modifiability.UNMODIFIABLE, Modifiability.VIEW]
    }

    def 'equality and the texts ignore the mark'() {
        def plain = nonNull(STRING)
        def marked = plain.withModifiability(Modifiability.UNMODIFIABLE)

        expect:
        marked == plain
        marked.hashCode() == plain.hashCode()
        marked.toString() == plain.toString()
        marked.text() == plain.text()
    }

    def 'the parts agree if each mark does, at each depth: #name'() {
        def sourceUse = nonNull(BOX, nonNull(BOX, new TypeUse(BOX, NON_NULL, [], source)))
        def targetUse = nonNull(BOX, nonNull(BOX, new TypeUse(BOX, NON_NULL, [], target)))

        expect:
        sourceUse.partsAgree(targetUse) == agree

        where:
        name                       | source                     | target                     | agree
        'no marks'                 | Modifiability.MODIFIABLE   | Modifiability.MODIFIABLE   | true
        'a marked target'          | Modifiability.MODIFIABLE   | Modifiability.UNMODIFIABLE | false
        'both unmodifiable'        | Modifiability.UNMODIFIABLE | Modifiability.UNMODIFIABLE | true
        'a view'                   | Modifiability.VIEW         | Modifiability.UNMODIFIABLE | false
    }

    def 'the mark of the type itself is no mark of a part'() {
        def marked = new TypeUse(BOX, NON_NULL, [nonNull(BOX)], Modifiability.UNMODIFIABLE)

        expect:
        nonNull(BOX, nonNull(BOX)).partsAgree(marked)
    }

    def 'parts that the other use does not have are not compared'() {
        def marked = new TypeUse(BOX, NON_NULL, [], Modifiability.VIEW)

        expect:
        nonNull(BOX, nonNull(BOX), marked).partsAgree(nonNull(BOX, nonNull(BOX)))
        nonNull(BOX, nonNull(BOX)).partsAgree(nonNull(BOX, nonNull(BOX), marked))
    }

    def 'the part of a wildcard is its bound: #name'() {
        def marked = new TypeUse(BOX, NON_NULL, [], Modifiability.UNMODIFIABLE)
        def wildcard = nonNull(FakeType.marker(TypeKind.WILDCARD), bound == 'marked' ? marked : nonNull(BOX))

        expect:
        nonNull(BOX, nonNull(BOX)).partsAgree(nonNull(BOX, wildcard)) == agree

        where:
        name                 | bound    | agree
        'a marked bound'     | 'marked' | false
        'a bound, no mark'   | 'plain'  | true
    }

    def 'a wildcard without a bound stands for itself, as does a type with parts'() {
        def wildcard = nonNull(FakeType.marker(TypeKind.WILDCARD))
        def box = nonNull(BOX, nonNull(BOX))

        expect:
        wildcard.bound().is(wildcard)
        box.bound().is(box)
    }

    def 'the bound of a wildcard of a source counts too'() {
        def marked = new TypeUse(BOX, NON_NULL, [], Modifiability.UNMODIFIABLE)
        def wildcard = nonNull(FakeType.marker(TypeKind.WILDCARD), marked)

        expect:
        !nonNull(BOX, wildcard).partsAgree(nonNull(BOX, nonNull(BOX)))
    }

    def 'the mark of #kind counts: #counts'() {
        TypeMirror type = typeOf

        expect:
        new TypeUse(type, NON_NULL, []).takesMark() == counts

        and:
        nonNull(BOX, nonNull(BOX)).partsAgree(nonNull(BOX, new TypeUse(type, NON_NULL, [], Modifiability.VIEW))) == !counts

        where:
        kind                              | typeOf                                                  | counts
        'an interface'                    | FakeType.declared(element(ElementKind.INTERFACE))       | true
        'a class with a type argument'    | FakeType.declared(element(ElementKind.CLASS), STRING)   | true
        'a class without a type argument' | FakeType.declared(element(ElementKind.CLASS))           | false
        'an array'                        | FakeType.marker(TypeKind.ARRAY)                         | false
        'a type variable'                 | FakeType.marker(TypeKind.TYPEVAR)                       | true
    }

    def 'the marks of a use name each part'() {
        def marked = new TypeUse(STRING, NON_NULL, [], Modifiability.UNMODIFIABLE)

        expect:
        nonNull(STRING, nonNull(STRING), marked).modifiabilities() == [
                Modifiability.MODIFIABLE, Modifiability.MODIFIABLE, Modifiability.UNMODIFIABLE]
    }

    def 'the parts are a copy that cannot be changed'() {
        def parts = [nonNull(STRING)]
        def use = new TypeUse(FakeType.declared(LIST, STRING), NON_NULL, parts)

        when:
        parts.clear()
        use.arguments.clear()

        then:
        thrown(UnsupportedOperationException)
        0 * _

        expect:
        use.arguments == [nonNull(STRING)]
    }

    def 'withNullness changes the nullness of the outermost part only'() {
        def use = nonNull(FakeType.declared(LIST, STRING), nullable(STRING))

        expect:
        verifyAll(use.withNullness(NULLABLE)) {
            type.is(use.type)
            nullness == NULLABLE
            arguments == [nullable(STRING)]
        }
    }

    def 'a nullable use can be absent, and no container is asked'() {
        ResolveCtx ctx = Mock()

        when:
        def absent = nullable(STRING).canBeAbsent(ctx)

        then:
        0 * _

        expect:
        absent
    }

    def 'a non-null use can be absent if it is a presence container: #view'() {
        ResolveCtx ctx = Mock()
        def use = nonNull(STRING)

        when:
        def absent = use.canBeAbsent(ctx)

        then:
        1 * ctx.containerOf(use) >> Optional.ofNullable(view ? new ContainerView(Mock(view), use) : null)
        0 * _

        expect:
        absent == expected

        where:
        view     | expected
        null     | false
        Sequence | false
        Presence | true
    }

    def 'the text of #kind contains the nullness of each part and no annotation'() {
        expect:
        use.toString() == text

        where:
        kind                             | use                                                                             | text
        'a declared type'                | nonNull(STRING)                                                                 | 'java.lang.String!'
        'a nullable type'                | nullable(STRING)                                                                | 'java.lang.String?'
        'an annotated type'              | nullable(ANNOTATED_STRING)                                                      | 'java.lang.String?'
        'a type argument'                | nonNull(FakeType.declared(LIST, ANNOTATED_STRING), nullable(ANNOTATED_STRING))  | 'java.util.List!<java.lang.String?>'
        'a nested type argument'         | nonNull(listOf(listOf(STRING)), nullable(listOf(STRING), nonNull(STRING)))      | 'java.util.List!<java.util.List?<java.lang.String!>>'
        'two type arguments'             | nonNull(mapOf(STRING, STRING), nonNull(STRING), nullable(STRING))               | 'java.util.Map!<java.lang.String!,java.lang.String?>'
        'a raw type'                     | nonNull(FakeType.declared(LIST))                                                | 'java.util.List!'
        'an array'                       | nullable(FakeType.array(ANNOTATED_STRING), nonNull(ANNOTATED_STRING))           | 'java.lang.String![]?'
        'a primitive type'               | nonNull(primitive('@Deprecated int'))                                           | 'int!'
        'a type variable'                | nullable(variable('T', []))                                                     | 'T?'
        'a captured type variable'       | nonNull(variable('capture#1 of ?', []))                                         | 'capture#1 of ?!'
        'an annotated type variable'     | nullable(variable('@Nullable T', [standIn(AnnotationMirror, [:])]))             | 'T?'
        'a wildcard with a bound'        | nonNull(wildcard(ANNOTATED_STRING, null), nullable(ANNOTATED_STRING))           | '? extends java.lang.String?!'
        'a wildcard with a lower bound'  | nonNull(wildcard(null, ANNOTATED_STRING), nonNull(ANNOTATED_STRING))            | '? super java.lang.String!!'
        'a wildcard without a bound'     | nonNull(wildcard(null, null))                                                   | '?!'
        'a type of another kind'         | nonNull(FakeType.marker(TypeKind.NONE))                                         | 'NONE!'
        'a use that has not all parts'   | nonNull(FakeType.declared(LIST, STRING))                                        | 'java.util.List<java.lang.String>!'
        'an application of another kind' | nonNull(FakeType.marker(TypeKind.NONE), nonNull(STRING))                        | 'NONE!<java.lang.String!>'
    }

    def 'an error shows #kind as #text'() {
        expect:
        use.text() == text

        where:
        kind                            | use                                                                        | text
        'a declared type'               | nonNull(STRING)                                                            | 'java.lang.String'
        'a nullable type'               | nullable(ANNOTATED_STRING)                                                 | '@Nullable java.lang.String'
        'two type arguments'            | nonNull(mapOf(STRING, STRING), nonNull(STRING), nullable(STRING))          | 'java.util.Map<java.lang.String, @Nullable java.lang.String>'
        'a nullable type with parts'    | nullable(listOf(listOf(STRING)), nonNull(listOf(STRING), nullable(STRING))) | '@Nullable java.util.List<java.util.List<@Nullable java.lang.String>>'
        'an array'                      | nonNull(FakeType.array(ANNOTATED_STRING), nullable(ANNOTATED_STRING))      | '@Nullable java.lang.String[]'
        'a nullable array'              | nullable(FakeType.array(ANNOTATED_STRING), nonNull(ANNOTATED_STRING))      | 'java.lang.String @Nullable []'
        'a wildcard with a bound'       | nullable(wildcard(ANNOTATED_STRING, null), nullable(ANNOTATED_STRING))     | '? extends @Nullable java.lang.String'
        'a wildcard with a lower bound' | nullable(wildcard(null, ANNOTATED_STRING), nonNull(ANNOTATED_STRING))      | '? super java.lang.String'
        'a wildcard without a bound'    | nullable(wildcard(null, null))                                             | '?'
    }

    def 'a class in a generic class keeps the type arguments of the enclosing type'() {
        def inner = standIn(DeclaredType, [
                asElement       : { -> named('examples.Outer.Inner') },
                getTypeArguments: { -> [] },
                getEnclosingType: { -> enclosing }])

        expect:
        nonNull(inner).toString() == text

        where:
        enclosing                                          | text
        FakeType.declared(named('examples.Outer'))         | 'examples.Outer.Inner!'
        FakeType.declared(named('examples.Outer'), STRING) | 'examples.Outer<java.lang.String>.examples.Outer.Inner!'
    }

    def 'an annotation in the text of the type does not change the identity'() {
        def plain = nullable(STRING)
        def annotated = nullable(ANNOTATED_STRING)

        expect:
        plain == annotated
        plain.hashCode() == annotated.hashCode()
    }

    def 'two uses differ if #difference differs'() {
        expect:
        first != second

        where:
        difference                    | first                              | second
        'the type'                    | nonNull(STRING)                    | nonNull(FakeType.declared(LIST))
        'the nullness'                | nonNull(STRING)                    | nullable(STRING)
        'the nullness of an argument' | nonNull(listOf(STRING), nonNull(STRING)) | nonNull(listOf(STRING), nullable(STRING))
    }

    def 'the helper of the specs reads all parts of a fake type'() {
        expect:
        use(FakeType.array(listOf(STRING)), NULLABLE).toString() == 'java.util.List!<java.lang.String!>[]?'
    }

    private static TypeMirror listOf(final TypeMirror element) {
        FakeType.declared(LIST, element)
    }

    private static TypeMirror mapOf(final TypeMirror key, final TypeMirror value) {
        FakeType.declared(named('java.util.Map'), key, value)
    }

    private static TypeMirror primitive(final String text) {
        standIn(PrimitiveType, [getKind: { -> TypeKind.INT }, toString: { -> text }])
    }

    private static TypeMirror variable(final String text, final List<AnnotationMirror> annotations) {
        standIn(TypeVariable, [
                getAnnotationMirrors: { -> annotations },
                asElement           : { -> standIn(TypeParameterElement, [toString: { -> 'T' }]) },
                toString            : { -> text }])
    }

    private static TypeMirror wildcard(final TypeMirror extendsBound, final TypeMirror superBound) {
        standIn(WildcardType, [
                getExtendsBound: { -> extendsBound },
                getSuperBound  : { -> superBound },
                toString       : { -> '?' }])
    }

    private static TypeElement element(final ElementKind kind) {
        standIn(TypeElement, [getKind: { -> kind }, toString: { -> 'Some' }])
    }

    private static TypeElement named(final String name) {
        standIn(TypeElement, [toString: { -> name }, getKind: { -> ElementKind.CLASS }])
    }

    /** A coerced stand-in: only the members listed are answered. */
    private static <T> T standIn(final Class<T> type, final Map<String, Closure> members) {
        members.asType(type)
    }
}
