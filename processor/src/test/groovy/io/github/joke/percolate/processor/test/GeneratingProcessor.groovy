package io.github.joke.percolate.processor.test

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement

/**
 * A processor that generates one source file in the first round.
 */
class GeneratingProcessor extends AbstractProcessor {

    private final String typeName

    private final String text

    private boolean done

    GeneratingProcessor(String typeName, String text) {
        this.typeName = typeName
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
    boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnvironment) {
        if (!done) {
            done = true
            processingEnv.filer.createSourceFile(typeName).openWriter().withCloseable { it << text }
        }
        false
    }
}
