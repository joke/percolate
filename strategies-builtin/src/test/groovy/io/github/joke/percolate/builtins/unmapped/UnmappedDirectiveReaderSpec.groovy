package io.github.joke.percolate.builtins.unmapped

import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.spi.directive.DirectiveSink
import io.github.joke.percolate.spi.directive.LevelSink
import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.spi.directive.UnmappedSide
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
class UnmappedDirectiveReaderSpec extends Specification {

    DirectiveSink sink = Mock()
    LevelSink mapperSink = Mock()

    @Subject
    UnmappedDirectiveReader reader = new UnmappedDirectiveReader()

    def 'a method with #annotation declares #side as #level'() {
        when:
        def compilation = compile('', "@Unmapped(${annotation})")

        then:
        1 * sink.unmapped(side, level)
        0 * _

        expect:
        compilation.errors().empty

        where:
        annotation                                                 | side                | level
        'target = Unmapped.Level.ERROR'                            | UnmappedSide.TARGET | UnmappedLevel.ERROR
        'target = Unmapped.Level.WARN'                             | UnmappedSide.TARGET | UnmappedLevel.WARN
        'source = Unmapped.Level.IGNORE'                           | UnmappedSide.SOURCE | UnmappedLevel.IGNORE
        'source = Unmapped.Level.WARN, target = Unmapped.Level.INHERIT' | UnmappedSide.SOURCE | UnmappedLevel.WARN
    }

    def 'both sides are declared'() {
        when:
        compile('', '@Unmapped(source = Unmapped.Level.ERROR, target = Unmapped.Level.WARN)')

        then:
        1 * sink.unmapped(UnmappedSide.TARGET, UnmappedLevel.WARN)
        1 * sink.unmapped(UnmappedSide.SOURCE, UnmappedLevel.ERROR)
        0 * _
    }

    def 'an annotation without a level is refused: #annotation'() {
        when:
        compile('', annotation)

        then:
        1 * sink.reject({ it != null }, '@Unmapped states no level. Add target = ... or source = ..., or remove it')
        0 * _

        where:
        annotation << ['@Unmapped', '@Unmapped(source = Unmapped.Level.INHERIT)']
    }

    def 'the annotation of the mapper type is read'() {
        when:
        def compilation = compile('@Unmapped(source = Unmapped.Level.ERROR)', '')

        then:
        1 * mapperSink.unmapped(UnmappedSide.SOURCE, UnmappedLevel.ERROR)
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'an annotation of the mapper type without a level is refused'() {
        when:
        compile('@Unmapped', '')

        then:
        1 * mapperSink.reject({ it != null },
                '@Unmapped states no level. Add target = ... or source = ..., or remove it')
        0 * _
    }

    private compile(String onType, String onMethod) {
        def source = JavaFileObjects.forSourceLines('examples.People',
                'package examples;',
                'import io.github.joke.percolate.Unmapped;',
                onType,
                'interface People {',
                onMethod,
                '    Object map(Object person);',
                '}')
        Compiler.javac().withProcessors(reading()).compile(source)
    }

    private AbstractProcessor reading() {
        def read = { TypeElement type ->
            reader.readMapper(type, mapperSink)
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
