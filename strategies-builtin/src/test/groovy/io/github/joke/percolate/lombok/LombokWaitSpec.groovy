package io.github.joke.percolate.lombok

import com.google.testing.compile.Compilation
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

import static io.github.joke.percolate.test.ErrorText.summary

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

    def 'a Lombok class that a processor generates after other new classes is complete, with #first first'() {
        def generator = new RoundGeneratingProcessor([
                [First: 'class First {}'],
                [Second: 'class Second {}'],
                [Target: 'public class Target { public void setName(String name) {} ' +
                        '@lombok.Setter private String surname; }'],
        ])

        when:
        def compilation = compileWith(first, generator,
                javaFile('Source', 'public class Source { public String getName() { return "n"; } ' +
                        'public String getSurname() { return "s"; } }'),
                javaFile('TheMapper', '@io.github.joke.percolate.Mapper public interface TheMapper {',
                        '    @io.github.joke.percolate.MapAll(source = "source")',
                        '    Target map(Source source);',
                        '}'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.warnings() == []
        compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).toString()
                .contains('result.setSurname(surname)')

        where:
        first << ['lombok', 'percolate']
    }

    def 'a delegate of a generated class is a second supplier, with #first first'() {
        def generator = new RoundGeneratingProcessor([[
                Surname: 'public interface Surname { String getSurname(); }',
                A: 'public class A { @lombok.experimental.Delegate private Surname surname; ' +
                        'public String getName() { return "n"; } }',
                B: 'public class B { public String getSurname() { return "s"; } }',
        ]])

        when:
        def compilation = compileWith(first, generator,
                javaFile('Target', 'public class Target { public Target(String name, String surname) {} }'),
                javaFile('TheMapper', '@io.github.joke.percolate.Mapper public interface TheMapper {',
                        '    @io.github.joke.percolate.MapAll(source = "a")',
                        '    @io.github.joke.percolate.MapAll(source = "b")',
                        '    Target map(A a, B b);',
                        '}'))
        def errors = compilation.errors().collect { summary(it.getMessage(null)) }

        then:
        0 * _

        expect:
        errors.size() == 1
        errors.first().startsWith(
                'map(test.A,test.B): more than one @MapAll supplies \'surname\' (a.surname, b.surname)')

        where:
        first << ['lombok', 'percolate']
    }

    def 'a mapper that a processor generates waits as one from source does, with #first first'() {
        def generator = new RoundGeneratingProcessor([[
                TheMapper: '@io.github.joke.percolate.Mapper public interface TheMapper { ' +
                        '@io.github.joke.percolate.MapAll(source = "source") Target map(Source source); }',
        ]])

        when:
        def compilation = compileWith(first, generator,
                javaFile('Source', '@lombok.Value public class Source { String name; String surname; }'),
                javaFile('Target', 'public class Target { public void setName(String name) {} ' +
                        '@lombok.Setter private String surname; }'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.warnings() == []
        compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).toString()
                .contains('result.setSurname(surname)')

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
        compilation.errors().collect { summary(it.getMessage(null)) }
                .count { it.contains('source.name') } == 1
        compilation.errors().size() == 1
    }

    private static Compilation compileWith(final String first, final Processor generator,
            final JavaFileObject... sources) {
        def lombok = lombok()
        def percolate = new PercolateProcessor()
        Compiler.javac()
                .withProcessors(first == 'lombok' ? [lombok, percolate, generator] : [percolate, lombok, generator])
                .compile(sources)
    }

    private static JavaFileObject javaFile(final String name, final String... lines) {
        JavaFileObjects.forSourceLines("test.${name}", 'package test;', *lines)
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

    /** Generates the classes of the package {@code test}, one group in each round. */
    private static final class RoundGeneratingProcessor extends AbstractProcessor {

        private final List<Map<String, String>> groups

        private int round

        RoundGeneratingProcessor(final List<Map<String, String>> groups) {
            this.groups = groups
        }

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
            if (round < groups.size()) {
                def filer = processingEnv.filer
                groups[round].each { name, source ->
                    filer.createSourceFile("test.${name}")
                            .openWriter().withCloseable { it.write("package test; ${source}") }
                }
            }
            round++
            false
        }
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
