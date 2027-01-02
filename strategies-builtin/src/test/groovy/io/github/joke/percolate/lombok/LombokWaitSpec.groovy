package io.github.joke.percolate.lombok

import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.Processor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.tools.JavaFileObject

/**
 * The round in which percolate generates a mapper: it waits for Lombok only if Lombok runs and a class uses it.
 */
@Tag('integration')
class LombokWaitSpec extends Specification {

    RoundRecordingProcessor recorder = new RoundRecordingProcessor()

    def 'a mapper of Lombok classes is no late file and other processors get it, with #first first'() {
        def lombok = lombok()
        def percolate = new PercolateProcessor()

        when:
        def compilation = Compiler.javac()
                .withProcessors(first == 'lombok' ? [lombok, percolate, recorder] : [percolate, lombok, recorder])
                .withOptions('-Werror')
                .compile(sources('@lombok.Value public class Source { String name; }'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.warnings() == []
        recorder.rounds['test.TheMapperImpl'] == 4

        where:
        first << ['lombok', 'percolate']
    }

    def 'without a class that uses Lombok the mapper is generated in the first round, with #first first'() {
        def lombok = lombok()
        def percolate = new PercolateProcessor()

        when:
        def compilation = Compiler.javac()
                .withProcessors(first == 'lombok' ? [lombok, percolate, recorder] : [percolate, lombok, recorder])
                .compile(sources('public class Source { public String getName() { return "n"; } }'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        // The second round is the first one that can see a file of the first round.
        recorder.rounds['test.TheMapperImpl'] == 2

        where:
        first << ['lombok', 'percolate']
    }

    def 'a mapper is generated in the last round if Lombok is on the path but does not run'() {
        when:
        def compilation = Compiler.javac()
                .withProcessors(new PercolateProcessor())
                .compile(sources('@lombok.ToString public class Source { public String getName() { return "n"; } }'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.generatedSourceFile('test.TheMapperImpl').present
        compilation.warnings().any { it.getMessage(null).contains('last round') }
    }

    def 'the errors of a mapper are reported if Lombok is on the path but does not run'() {
        when:
        def compilation = Compiler.javac()
                .withProcessors(new PercolateProcessor())
                .compile(sources('@lombok.Value public class Source { private String name; }'))

        then:
        0 * _

        expect:
        compilation.errors().any { it.getMessage(null).contains('source.name') }
    }

    private static List<JavaFileObject> sources(final String source) {
        [
                JavaFileObjects.forSourceLines('test.Source', 'package test;', source),
                JavaFileObjects.forSourceLines('test.Target',
                        'package test;',
                        'public class Target { public Target(String name) {} }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                        '    Target map(Source source);',
                        '}'),
        ]
    }

    // Lombok exports no processor class. The build tools find this one through the service file of its jar.
    private static Processor lombok() {
        def type = Class.forName('lombok.launch.AnnotationProcessorHider$AnnotationProcessor')
        def constructor = type.declaredConstructors.first()
        constructor.accessible = true
        constructor.newInstance() as Processor
    }

    /** Records the round in which each root element appears first. */
    private static final class RoundRecordingProcessor extends AbstractProcessor {

        final Map<String, Integer> rounds = [:]

        private int round

        @Override
        Set<String> getSupportedAnnotationTypes() {
            ['*'] as Set
        }

        @Override
        SourceVersion getSupportedSourceVersion() {
            SourceVersion.latestSupported()
        }

        @Override
        boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnvironment) {
            round++
            if (!roundEnvironment.processingOver()) {
                roundEnvironment.rootElements.each { rounds.putIfAbsent(it.toString(), round) }
            }
            false
        }
    }
}
