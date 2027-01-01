package io.github.joke.percolate.builtins.subtype

import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.directive.DirectiveSink
import io.github.joke.percolate.spi.directive.Reversal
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
class MapSubtypeDirectiveReaderSpec extends Specification {

    DirectiveSink sink = Mock()

    @Subject
    MapSubtypeDirectiveReader reader = new MapSubtypeDirectiveReader()

    def 'each declaration gives one branch with the names of both classes, also of a nested class'() {
        def source = JavaFileObjects.forSourceLines('examples.Pets',
                'package examples;',
                'import io.github.joke.percolate.MapSubtype;',
                'interface Pets {',
                '    class Dog {}',
                '    class DogDto {}',
                '    @MapSubtype(source = DogDto.class, target = Dog.class)',
                '    @MapSubtype(source = Integer.class, target = Long.class)',
                '    Object map(Object pet);',
                '}')

        when:
        def compilation = Compiler.javac().withProcessors(reading()).compile(source)

        then:
        1 * sink.branch { DirectiveInput input ->
            verifyAll(input) {
                key == '@MapSubtype'
                members == [source: 'examples.Pets.DogDto', target: 'examples.Pets.Dog']
                reversal == Optional.of(Reversal.refused('', '@MapSubtype cannot be reversed'))
            }
        }
        1 * sink.branch { DirectiveInput input ->
            input.members == [source: 'java.lang.Integer', target: 'java.lang.Long']
        }
        0 * _

        expect:
        compilation.errors().empty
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
