package io.github.joke.percolate.lombok

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.tools.Diagnostic

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A class whose superclass a different processor generates: in the first round its inherited members are not there, so
 * percolate has to ask again instead of building the object without them.
 */
@Tag('integration')
class GeneratedSupertypeSpec extends Specification {

    def 'an inherited property of a generated superclass needs a supply, with percolate #order'() {
        when:
        def compilation = compile(order, targets)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) } == errors
        compilation.diagnostics().findAll { it.kind == Diagnostic.Kind.WARNING }.every {
            !it.getMessage(null).contains('last round')
        }

        where:
        order   | targets            | errors
        'first' | ['name', 'note']   | []
        'last'  | ['name', 'note']   | []
        'first' | ['name']           | [MISSING]
        'last'  | ['name']           | [MISSING]
    }

    def 'a warning of a mapper that waits for a later round is reported one time, with percolate #order'() {
        when:
        def compilation = compile(order, ['name'], '@io.github.joke.percolate.Unmapped(' +
                'target = io.github.joke.percolate.Unmapped.Level.WARN)')

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.warnings()*.getMessage(null) == ['map(test.Source): nothing sets \'note\' of Target. Add ' +
                '@Map(target = "note", ...), or keep the default of the class with @Ignore(target = "note")']

        where:
        order << ['first', 'last']
    }

    def 'a source with a generated superclass is checked in the later round, with percolate #order'() {
        when:
        def compilation = compileSource(order)

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.warnings()*.getMessage(null) == ['map(test.Source): nothing reads \'source.extra\' of Source. ' +
                'Map it with @Map(target = "...", source = "source.extra"), or leave it out with ' +
                '@Ignore(source = "source.extra")']

        where:
        order << ['first', 'last']
    }

    private static Compilation compileSource(final String order) {
        def percolate = new PercolateProcessor()
        def generator = new BaseGenerator('public class Base { private String extra; ' +
                'public String getExtra() { return extra; } private String left; ' +
                'public String getLeft() { return left; } }')
        def processors = order == 'first' ? [percolate, generator] : [generator, percolate]
        Compiler.javac().withProcessors(processors).compile(
                JavaFileObjects.forSourceLines('test.Source',
                        'package test;',
                        'public class Source extends Base { private String name; ' +
                                'public String getName() { return name; } }'),
                JavaFileObjects.forSourceLines('test.Target',
                        'package test;',
                        'public class Target { public void setName(String name) {} }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                        '    @io.github.joke.percolate.Ignore(source = "source.left")',
                        '    @io.github.joke.percolate.Unmapped(source = io.github.joke.percolate.Unmapped.Level.WARN)',
                        '    Target map(Source source);',
                        '}'))
    }

    private static final String MISSING = 'map(test.Source): nothing sets \'note\' of Target. Add @Map(target = "note", ' +
            '...), or keep the default of the class with @Ignore(target = "note")'

    private static Compilation compile(final String order, final List<String> targets, final String level = '') {
        def percolate = new PercolateProcessor()
        def generator = new BaseGenerator()
        def processors = order == 'first' ? [percolate, generator] : [generator, percolate]
        def maps = targets.collect { "@io.github.joke.percolate.Map(target = \"${it}\", source = \"source.name\")" }
        Compiler.javac().withProcessors(processors).compile(
                JavaFileObjects.forSourceLines('test.Source',
                        'package test;',
                        'public class Source { public String getName() { return "n"; } }'),
                JavaFileObjects.forSourceLines('test.Target',
                        'package test;',
                        'public class Target extends Base { public void setName(String name) {} }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        *maps,
                        level,
                        '    Target map(Source source);',
                        '}'))
    }

    // Generates test.Base in the first round.
    private static final class BaseGenerator extends AbstractProcessor {

        private final String text
        private boolean written

        BaseGenerator(final String text = 'public class Base { public void setNote(String note) {} }') {
            this.text = text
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
        boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment round) {
            if (!written) {
                written = true
                processingEnv.filer.createSourceFile('test.Base').openWriter().withCloseable {
                    it.write("package test; ${text}".toString())
                }
            }
            false
        }
    }
}
