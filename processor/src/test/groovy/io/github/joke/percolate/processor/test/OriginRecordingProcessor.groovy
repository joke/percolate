package io.github.joke.percolate.processor.test

import io.github.joke.percolate.processor.PercolateProcessor

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.Filer
import javax.annotation.processing.ProcessingEnvironment
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.tools.FileObject
import javax.tools.JavaFileManager
import javax.tools.JavaFileObject

/**
 * The real {@link PercolateProcessor} behind a {@link Filer} that records, per written file, the originating
 * elements it was created with. javac itself discards them, so a compilation result cannot show them.
 */
class OriginRecordingProcessor extends AbstractProcessor {

    final Map<String, List<String>> origins = [:]

    private final PercolateProcessor delegate = new PercolateProcessor()

    @Override
    synchronized void init(ProcessingEnvironment environment) {
        super.init(environment)
        delegate.init(new RecordingEnvironment(environment, new RecordingFiler(environment.filer, origins)))
    }

    @Override
    boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnvironment) {
        delegate.process(annotations, roundEnvironment)
    }

    @Override
    Set<String> getSupportedOptions() {
        delegate.supportedOptions
    }

    @Override
    Set<String> getSupportedAnnotationTypes() {
        delegate.supportedAnnotationTypes
    }

    @Override
    SourceVersion getSupportedSourceVersion() {
        delegate.supportedSourceVersion
    }

    private static class RecordingEnvironment implements ProcessingEnvironment {

        @Delegate
        private final ProcessingEnvironment environment

        private final Filer recording

        RecordingEnvironment(ProcessingEnvironment environment, Filer recording) {
            this.environment = environment
            this.recording = recording
        }

        @Override
        Filer getFiler() {
            recording
        }
    }

    private static class RecordingFiler implements Filer {

        private final Filer filer
        private final Map<String, List<String>> origins

        RecordingFiler(Filer filer, Map<String, List<String>> origins) {
            this.filer = filer
            this.origins = origins
        }

        @Override
        JavaFileObject createSourceFile(CharSequence name, Element... elements) {
            record(name, elements)
            filer.createSourceFile(name, elements)
        }

        @Override
        JavaFileObject createClassFile(CharSequence name, Element... elements) {
            record(name, elements)
            filer.createClassFile(name, elements)
        }

        @Override
        FileObject createResource(
                JavaFileManager.Location location, CharSequence module, CharSequence name, Element... elements) {
            record(name, elements)
            filer.createResource(location, module, name, elements)
        }

        @Override
        FileObject getResource(JavaFileManager.Location location, CharSequence module, CharSequence name) {
            filer.getResource(location, module, name)
        }

        private void record(CharSequence name, Element[] elements) {
            origins[name.toString()] = elements*.toString()
        }
    }
}
