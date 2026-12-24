package io.github.joke.percolate.docs.nullness

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.TempDir

import javax.tools.JavaFileObject
import java.nio.file.Files
import java.nio.file.Path

/**
 * Backs the error for hidden annotations in the manual: the text that the pages show is the text that the processor
 * reports, materialised to {@code build/generated-doc-examples/nullness/}. The build uses a JDK that hides nothing,
 * so a probe without its annotation comes first on the class path.
 */
@Tag('integration')
class HiddenAnnotationDocExampleSpec extends Specification {

    private static final JavaFileObject PERSON = JavaFileObjects.forResource('examples/nullness/hidden/Person.java')

    private static final JavaFileObject PERSON_MAPPER =
            JavaFileObjects.forResource('examples/nullness/hidden/PersonMapper.java')

    private static final JavaFileObject BLIND_PROBE = PercolateCompiler.source(
            'io.github.joke.percolate.TypeAnnotationProbe',
            'package io.github.joke.percolate;',
            'public interface TypeAnnotationProbe { String probe(); }')

    @TempDir
    Path library

    def 'a compiled class with a hidden annotation is an error, which the value ignore switches off'() {
        compileLibrary()

        when:
        Compilation reported = compile([])
        Compilation ignored = compile(['-Apercolate.nullness.unreadable=ignore'])
        def error = reported.errors().first().getMessage(null)
        materialise('hidden/error.txt', "error: ${error}\n")

        then:
        0 * _

        expect:
        reported.errors().size() == 1
        error.startsWith('cannot read the @Nullable annotations of the compiled class com.acme.Person')
        ignored.errors().empty
    }

    private void compileLibrary() {
        def compilation = Compiler.javac().compile(PERSON, BLIND_PROBE)
        assert compilation.errors().empty
        compilation.generatedFiles().each {
            def file = library.resolve(it.toUri().path.replaceFirst('^/CLASS_OUTPUT/', ''))
            Files.createDirectories(file.parent)
            Files.write(file, it.openInputStream().readAllBytes())
        }
    }

    private Compilation compile(final List<String> options) {
        def classpath = System.getProperty('java.class.path').split(File.pathSeparator).collect { new File(it) }
        Compiler.javac()
                .withProcessors(new PercolateProcessor())
                .withClasspath([library.toFile()] + classpath)
                .withOptions(options)
                .compile(PERSON_MAPPER)
    }

    private void materialise(final String relativePath, final String content) {
        def file = new File("build/generated-doc-examples/nullness/${relativePath}")
        file.parentFile.mkdirs()
        file.text = content
    }
}
