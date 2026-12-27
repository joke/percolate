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
        compilation.errors()*.getMessage(null) == errors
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

        private boolean written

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
                    it.write('package test; public class Base { public void setNote(String note) {} }')
                }
            }
            false
        }
    }
}
