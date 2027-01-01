package io.github.joke.percolate.builtins.unmapped

import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.spi.directive.DirectiveSink
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.lang.model.util.ElementFilter

/** The reader runs on the elements of a real compilation, because it reads annotation mirrors. */
@Tag('unit')
class IgnoreDirectiveReaderSpec extends Specification {

    DirectiveSink sink = Mock()

    @Subject
    IgnoreDirectiveReader reader = new IgnoreDirectiveReader()

    def 'each name of the target is one declaration'() {
        when:
        def compilation = compile(
                '@Ignore(target = "version")',
                '@Ignore(target = {"createdAt", "address.city"})')

        then:
        1 * sink.ignoreTarget(['version']) { it != null }
        1 * sink.ignoreTarget(['createdAt']) { it != null }
        1 * sink.ignoreTarget(['address', 'city']) { it != null }
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'each name of the source is one declaration'() {
        when:
        def compilation = compile('@Ignore(source = {"person.password", "note"})')

        then:
        1 * sink.ignoreSource(['person', 'password']) { it != null }
        1 * sink.ignoreSource(['note']) { it != null }
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'an annotation that #name is refused'() {
        when:
        def compilation = compile(annotation)

        then:
        1 * sink.reject({ it != null }, message)
        0 * _

        expect:
        compilation.errors().empty

        where:
        name                 | annotation                                              | message
        'names both sides'   | '@Ignore(source = "person.password", target = "version")' | '@Ignore names a source and a target. ' +
                'Use two annotations: @Ignore(source = ...) and @Ignore(target = ...)'
        'names no side'      | '@Ignore'                                               | '@Ignore names nothing. ' +
                'Add target = ... or source = ..., or remove it'
        'has an empty list'  | '@Ignore(target = {})'                                  | '@Ignore has an empty list. ' +
                'Name a property, or remove it'
        'has an empty source' | '@Ignore(source = {})'                                 | '@Ignore has an empty list. ' +
                'Name a property, or remove it'
    }

    private compile(String... annotations) {
        def source = JavaFileObjects.forSourceLines('examples.People',
                'package examples;',
                'import io.github.joke.percolate.Ignore;',
                'interface People {',
                annotations.join(' '),
                '    Object map(Object person);',
                '}')
        Compiler.javac().withProcessors(reading()).compile(source)
    }

    private AbstractProcessor reading() {
        def read = { TypeElement type ->
            ElementFilter.methodsIn(type.enclosedElements).each { reader.readMethod(it, sink) }
        }
        new AbstractProcessor() {

            @Override
            Set<String> getSupportedAnnotationTypes() {
                ['*'] as Set
            }

            @Override
            SourceVersion getSupportedSourceVersion() {
                SourceVersion.latestSupported()
            }

            @Override
            boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
                ElementFilter.typesIn(round.rootElements).each { read(it) }
                false
            }
        }
    }
}
