package io.github.joke.percolate.diagnostics

import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement

import static com.google.testing.compile.CompilationSubject.assertThat

/**
 * A method that a mapper inherits from an interface which a different processor generates later is implemented, also
 * if the mapper does not extend that interface directly.
 */
@Tag('integration')
class LaterSupertypeSpec extends Specification {

    def 'a method of an interface that a later round generates is implemented'() {
        def compilation = Compiler.javac()
                .withProcessors(new PercolateProcessor(), new Generator())
                .compile(
                        JavaFileObjects.forSourceString('test.Base', 'package test; public interface Base extends Generated {}'),
                        JavaFileObjects.forSourceString('test.TheMapper',
                                'package test; @io.github.joke.percolate.Mapper public interface TheMapper extends Base {}'))

        expect:
        assertThat(compilation).succeeded()
        compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).toString()
                .contains('public String map(String a)')
    }

    private static final class Generator extends AbstractProcessor {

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
        boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
            if (!written) {
                written = true
                processingEnv.filer.createSourceFile('test.Generated').openWriter().withCloseable {
                    it.write('package test; public interface Generated { String map(String a); }')
                }
            }
            false
        }
    }
}
