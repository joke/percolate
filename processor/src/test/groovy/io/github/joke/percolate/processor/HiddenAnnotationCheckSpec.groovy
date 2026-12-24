package io.github.joke.percolate.processor

import io.github.joke.percolate.processor.nullability.ClassFileNullness
import io.github.joke.percolate.processor.nullability.HiddenTypeAnnotations
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import javax.lang.model.util.Elements

@Tag('unit')
class HiddenAnnotationCheckSpec extends Specification {

    private static final String ERROR = 'cannot read the @Nullable annotations of the compiled class com.acme.Person, ' +
            'because this compiler hides them. '
    private static final String ARGUMENT = 'Add the compiler argument -XDaddTypeAnnotationsToSymbol=true. ' +
            'If it is already set, update the JDK. '
    private static final String UPDATE = 'Use a recent version of JDK 17 or later. '
    private static final String IGNORE = 'To accept the risk, set -Apercolate.nullness.unreadable=ignore'

    HiddenTypeAnnotations hidden = Mock()
    ClassFileNullness classFiles = Mock()
    Elements elements = Mock()

    def 'the message for a compiler of version #version'() {
        expect:
        check(false, version).message('com.acme.Person') == ERROR + solution + IGNORE

        where:
        version || solution
        11      || UPDATE
        16      || UPDATE
        17      || ARGUMENT
        21      || ARGUMENT
        25      || ARGUMENT
    }

    def 'reports one error for each compiled class that names an annotation'() {
        def person = type('com.acme.Person')
        def address = type('com.acme.Address')
        def plain = type('com.acme.Plain')

        when:
        def errors = check(false, 11).errors(
                ['com.acme.Person', 'com.acme.Address', 'com.acme.Plain', 'com.acme.Gone'] as LinkedHashSet,
                [] as Set)

        then:
        1 * hidden.hidden >> true
        1 * elements.getTypeElement('com.acme.Person') >> person
        1 * elements.getTypeElement('com.acme.Address') >> address
        1 * elements.getTypeElement('com.acme.Plain') >> plain
        1 * elements.getTypeElement('com.acme.Gone') >> null
        1 * classFiles.namesNullableAnnotation(person) >> true
        1 * classFiles.namesNullableAnnotation(address) >> true
        1 * classFiles.namesNullableAnnotation(plain) >> false
        0 * _

        expect:
        errors*.message == [ERROR + UPDATE + IGNORE, (ERROR + UPDATE + IGNORE).replace('Person', 'Address')]
        errors*.severity == [Diagnostic.Severity.ERROR] * 2
    }

    def 'a class from source is not read, also if it is nested'() {
        def outer = type('com.acme.Outer')
        def inner = type('com.acme.Outer.Inner', outer)

        when:
        def errors = check(false, 21).errors(
                ['com.acme.Outer', 'com.acme.Outer.Inner'] as LinkedHashSet, ['com.acme.Outer'] as Set)

        then:
        1 * hidden.hidden >> true
        1 * elements.getTypeElement('com.acme.Outer') >> outer
        1 * elements.getTypeElement('com.acme.Outer.Inner') >> inner
        0 * _

        expect:
        errors.empty
    }

    def 'nothing is read if the compiler shows the annotations'() {
        when:
        def errors = check(false, 21).errors(['com.acme.Person'] as Set, [] as Set)

        then:
        1 * hidden.hidden >> false
        0 * _

        expect:
        errors.empty
    }

    def 'nothing is asked if the option is ignore'() {
        when:
        def errors = check(true, 21).errors(['com.acme.Person'] as Set, [] as Set)

        then:
        0 * _

        expect:
        errors.empty
    }

    private HiddenAnnotationCheck check(final boolean ignore, final int version) {
        def options = ProcessorOptions.builder()
                .customNullableAnnotations([] as Set)
                .customNonNullAnnotations([] as Set)
                .ignoreUnreadable(ignore)
                .raw([:])
                .build()
        new HiddenAnnotationCheck(options, hidden, classFiles, elements, version)
    }

    private TypeElement type(final String qualifiedName, final TypeElement enclosing = null) {
        Name name = Stub() { toString() >> qualifiedName }
        Stub(TypeElement) {
            getQualifiedName() >> name
            getEnclosingElement() >> (enclosing ?: Stub(PackageElement))
        }
    }
}
