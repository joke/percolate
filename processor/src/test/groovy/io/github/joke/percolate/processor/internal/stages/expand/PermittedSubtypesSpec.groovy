package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.test.CompilerProbe
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.ProcessingEnvironment

/**
 * The permitted subtypes as the compiler gives them.
 */
@Tag('unit')
class PermittedSubtypesSpec extends Specification {

    @Subject
    PermittedSubtypes subtypes = new PermittedSubtypes()

    def 'a sealed type gives its permitted subtypes in the order of the declaration: #declaration'() {
        expect:
        permitted("package test; public class Test {} ${declaration} " +
                'final class B implements S {} final class A implements S {}', 'test.S') == expected

        where:
        declaration                              | expected
        'sealed interface S permits B, A {}'     | ['test.B', 'test.A']
        'sealed interface S permits A, B {}'     | ['test.A', 'test.B']
        'sealed interface S {}'                  | ['test.B', 'test.A']
        'interface S {}'                         | []
    }

    def 'a class from a class file gives its permitted subtypes'() {
        expect:
        permitted('package test; public class Test {}', 'java.lang.constant.ConstantDesc')
                .contains('java.lang.String')
    }

    def 'the question exists in this compiler'() {
        expect:
        subtypes.question().get().name == 'getPermittedSubclasses'
    }

    def 'a compiler without the question gives no subtype'() {
        PermittedSubtypes spy = Spy()

        when:
        def found = spy.of(null)

        then:
        1 * spy.question() >> Optional.empty()
        1 * spy._
        0 * _

        expect:
        found == []
    }

    private List<String> permitted(final String code, final String name) {
        CompilerProbe.ask(code) { ProcessingEnvironment env ->
            subtypes.of(env.elementUtils.getTypeElement(name))*.toString()
        }
    }
}
