package io.github.joke.percolate.processor.test

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.ProcessingEnvironment
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.tools.JavaFileObject
import javax.tools.SimpleJavaFileObject
import javax.tools.ToolProvider

/**
 * Answers a question about types that only the real compiler knows, such as the supertypes of a class: it compiles one
 * source of the package {@code test} and calls the question in an annotation processor. Each call has its own compiler,
 * so nothing is shared between tests.
 */
final class CompilerProbe {

    private CompilerProbe() {
    }

    static <T> T ask(final String code, final Closure<T> question) {
        def processor = new QuestionProcessor(question)
        def source = new SimpleJavaFileObject(URI.create('string:///test/Test.java'), JavaFileObject.Kind.SOURCE) {
            @Override
            CharSequence getCharContent(final boolean ignoreEncodingErrors) {
                code
            }
        }
        def task = ToolProvider.systemJavaCompiler.getTask(null, null, null, ['-proc:only'], null, [source])
        task.processors = [processor]
        assert task.call()
        processor.answer as T
    }

    private static final class QuestionProcessor extends AbstractProcessor {
        private final Closure<?> question
        private Object answer

        QuestionProcessor(final Closure<?> question) {
            this.question = question
        }

        @Override
        Set<String> getSupportedAnnotationTypes() {
            ['*'] as Set
        }

        @Override
        SourceVersion getSupportedSourceVersion() {
            SourceVersion.latest()
        }

        @Override
        boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment round) {
            if (!round.processingOver()) {
                answer = question.call(processingEnv as ProcessingEnvironment)
            }
            false
        }
    }
}
