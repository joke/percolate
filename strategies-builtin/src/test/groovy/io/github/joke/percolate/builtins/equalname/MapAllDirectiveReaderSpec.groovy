package io.github.joke.percolate.builtins.equalname

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.spi.directive.DirectiveReader
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.directive.DirectiveSink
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

    def 'a declaration with #declaration gives the paths #target, #from and #over'() {
        when:
        def compilation = compile(declaration)

        then:
        1 * sink.bindAll(target, from, over) { it != null }
        0 * _

        expect:
        compilation.errors().empty

        where:
        declaration                                             | target              | from               | over
        '@MapAll'                                               | []                  | []                 | []
        '@MapAll(target = "address.home", source = "p.home")'   | ['address', 'home'] | ['p', 'home']      | []
        '@MapAll(target = "", source = "")'                     | []                  | []                 | []
        '@MapAll(over = "current")'                             | []                  | []                 | ['current']
        '@MapAll(source = "patch", over = "current.address")'   | []                  | ['patch']          | ['current', 'address']
    }

    def 'an empty over is rejected, and declares nothing: #declaration'() {
        when:
        def compilation = compile(declaration)

        then:
        1 * sink.reject({ it != null }, '@MapAll has an empty over. Name the second object, or remove over')
        0 * _

        expect:
        compilation.errors().empty

        where:
        declaration << ['@MapAll(over = "")', '@MapAll(source = "patch", over = "")']
    }

    def 'ServiceLoader discovers the reader'() {
        expect:
        ServiceLoader.load(Extension).stream()
                .map { it.get() }
                .filter { it instanceof DirectiveReader }
                .map { it.class.name }
                .collect(Collectors.toSet())
                .contains('io.github.joke.percolate.builtins.equalname.MapAllDirectiveReader')
    }

    private Compilation compile(final String declaration) {
        def source = JavaFileObjects.forSourceLines('examples.People',
                'package examples;',
                'import io.github.joke.percolate.MapAll;',
                'interface People {',
                "    ${declaration}",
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
