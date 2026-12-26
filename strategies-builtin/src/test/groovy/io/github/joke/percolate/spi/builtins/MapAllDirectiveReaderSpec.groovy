package io.github.joke.percolate.spi.builtins

import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.spi.DirectiveReader
import io.github.joke.percolate.spi.DirectiveSink
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.lang.model.util.ElementFilter
import java.util.stream.Collectors

/** The reader runs on the elements of a real compilation, because it reads annotation mirrors. */
@Tag('unit')
class MapAllDirectiveReaderSpec extends Specification {

    DirectiveSink sink = Mock()

    @Subject
    MapAllDirectiveReader reader = new MapAllDirectiveReader()

    def 'each declaration gives both paths, and a member that is not written gives an empty one'() {
        def source = JavaFileObjects.forSourceLines('examples.People',
                'package examples;',
                'import io.github.joke.percolate.MapAll;',
                'interface People {',
                '    @MapAll',
                '    @MapAll(target = "address.home", source = "person.home")',
                '    @MapAll(target = "", source = "")',
                '    Object map(Object person);',
                '}')

        when:
        def compilation = Compiler.javac().withProcessors(reading()).compile(source)

        then:
        2 * sink.bindAll([], []) { it != null }
        1 * sink.bindAll(['address', 'home'], ['person', 'home']) { it != null }
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'ServiceLoader discovers the reader'() {
        expect:
        ServiceLoader.load(DirectiveReader).stream()
                .map { it.get().class.name }
                .collect(Collectors.toSet())
                .contains('io.github.joke.percolate.spi.builtins.MapAllDirectiveReader')
    }

    private AbstractProcessor reading() {
        def read = { TypeElement type ->
            ElementFilter.methodsIn(type.enclosedElements).each { reader.read(it, sink) }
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
