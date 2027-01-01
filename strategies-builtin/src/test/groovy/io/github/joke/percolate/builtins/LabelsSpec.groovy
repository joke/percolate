package io.github.joke.percolate.builtins

import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import java.lang.reflect.InvocationTargetException
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link Labels} unit-tested over raw {@code javax.lang.model} tokens (never a {@link io.github.joke.percolate.spi.ResolveCtx}
 * question — {@code simple}/{@code conversion} read only the type's own {@code getKind}/{@code asElement}/
 * {@code getTypeArguments} structure). No javac.
 */
@Tag('unit')
class LabelsSpec extends Specification {

    def 'simple falls back to toString for a non-declared type (e.g. a primitive)'() {
        TypeMirror intType = Mock()

        when:
        def label = Labels.simple(intType)

        then:
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        0 * _

        expect:
        label == 'int'
    }

    def 'simple is the bare element name for a declared type with no type arguments'() {
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()

        when:
        def label = Labels.simple(stringType)

        then:
        1 * stringType.kind >> TypeKind.DECLARED
        1 * stringType.asElement() >> stringElement
        1 * stringElement.simpleName >> nameOf('String')
        1 * stringType.typeArguments >> []
        0 * _

        expect:
        label == 'String'
    }

    def 'simple recurses into a single type argument'() {
        DeclaredType optionalOfString = Mock()
        TypeElement optionalElement = Mock()
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()

        when:
        def label = Labels.simple(optionalOfString)

        then:
        1 * optionalOfString.kind >> TypeKind.DECLARED
        1 * optionalOfString.asElement() >> optionalElement
        1 * optionalElement.simpleName >> nameOf('Optional')
        1 * optionalOfString.typeArguments >> [stringType]
        1 * stringType.kind >> TypeKind.DECLARED
        1 * stringType.asElement() >> stringElement
        1 * stringElement.simpleName >> nameOf('String')
        1 * stringType.typeArguments >> []
        0 * _

        expect:
        label == 'Optional<String>'
    }

    def 'simple recurses into and joins multiple type arguments with a comma-space'() {
        DeclaredType mapOfStringInteger = Mock()
        TypeElement mapElement = Mock()
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()
        DeclaredType integerType = Mock()
        TypeElement integerElement = Mock()

        when:
        def label = Labels.simple(mapOfStringInteger)

        then:
        1 * mapOfStringInteger.kind >> TypeKind.DECLARED
        1 * mapOfStringInteger.asElement() >> mapElement
        1 * mapElement.simpleName >> nameOf('Map')
        1 * mapOfStringInteger.typeArguments >> [stringType, integerType]
        1 * stringType.kind >> TypeKind.DECLARED
        1 * stringType.asElement() >> stringElement
        1 * stringElement.simpleName >> nameOf('String')
        1 * stringType.typeArguments >> []
        1 * integerType.kind >> TypeKind.DECLARED
        1 * integerType.asElement() >> integerElement
        1 * integerElement.simpleName >> nameOf('Integer')
        1 * integerType.typeArguments >> []
        0 * _

        expect:
        label == 'Map<String, Integer>'
    }

    def 'simple recurses through nested generic arguments (e.g. Optional<Set<Address>>)'() {
        DeclaredType optionalOfSet = Mock()
        TypeElement optionalElement = Mock()
        DeclaredType setOfAddress = Mock()
        TypeElement setElement = Mock()
        DeclaredType addressType = Mock()
        TypeElement addressElement = Mock()

        when:
        def label = Labels.simple(optionalOfSet)

        then:
        1 * optionalOfSet.kind >> TypeKind.DECLARED
        1 * optionalOfSet.asElement() >> optionalElement
        1 * optionalElement.simpleName >> nameOf('Optional')
        1 * optionalOfSet.typeArguments >> [setOfAddress]
        1 * setOfAddress.kind >> TypeKind.DECLARED
        1 * setOfAddress.asElement() >> setElement
        1 * setElement.simpleName >> nameOf('Set')
        1 * setOfAddress.typeArguments >> [addressType]
        1 * addressType.kind >> TypeKind.DECLARED
        1 * addressType.asElement() >> addressElement
        1 * addressElement.simpleName >> nameOf('Address')
        1 * addressType.typeArguments >> []
        0 * _

        expect:
        label == 'Optional<Set<Address>>'
    }

    def 'conversion joins the from/to simple names with the glyph arrow'() {
        TypeMirror intType = Mock()
        DeclaredType longWrapperType = Mock()
        TypeElement longElement = Mock()

        when:
        def label = Labels.conversion(intType, longWrapperType)

        then:
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        1 * longWrapperType.kind >> TypeKind.DECLARED
        1 * longWrapperType.asElement() >> longElement
        1 * longElement.simpleName >> nameOf('Long')
        1 * longWrapperType.typeArguments >> []
        0 * _

        expect:
        label == 'int' + Labels.ARROW + 'Long'
        label == 'int→Long'
    }

    def 'a type use is named by its type'() {
        TypeMirror intType = Mock()
        TypeMirror longType = Mock()

        when:
        def labels = [
                Labels.simple(TypeUse.nonNull(intType)),
                Labels.conversion(TypeUse.nonNull(intType), TypeUse.nullable(longType)),
        ]

        then:
        2 * intType.kind >> TypeKind.INT
        1 * longType.kind >> TypeKind.LONG
        2 * intType.toString() >> 'int'
        1 * longType.toString() >> 'long'
        0 * _

        expect:
        labels == ['int', 'int' + Labels.ARROW + 'long']
    }

    // The @UtilityClass contract: Lombok generates a private constructor that refuses instantiation. Nothing in
    // production calls it, so it is exercised here — the holder is a namespace, and a stray `new Labels()` from a
    // future edit must keep failing rather than quietly producing an instance.
    def 'the holder refuses instantiation'() {
        def constructor = Labels.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
