package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag
import spock.lang.TempDir

import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.ToolProvider
import java.nio.file.Files
import java.nio.file.Path

/**
 * Two modules of one compilation can each have a mapper with the same qualified name. The compiler cannot create a
 * class for such a name, so percolate has to report each mapper, and must not lose one without a message.
 */
@Tag('integration')
class ModuleMapperSpec extends Specification {

    @TempDir
    Path directory

    def 'a mapper name that two modules have is reported for each mapper, and not lost'() {
        def sources = ['first', 'second'].collectMany { module ->
            [
                    write("src/${module}/module-info.java", "module ${module} { requires java.compiler; }"),
                    write("src/${module}/test/TheMapper.java",
                            'package test; @io.github.joke.percolate.Mapper public interface TheMapper {}'),
            ]
        }
        def compiler = ToolProvider.systemJavaCompiler
        def files = compiler.getStandardFileManager(null, null, null)
        def options = [
                '-d', directory.resolve('out').toString(),
                '--module-source-path', directory.resolve('src').toString(),
                '-classpath', System.getProperty('java.class.path'),
                '--add-reads', 'first=ALL-UNNAMED',
                '--add-reads', 'second=ALL-UNNAMED',
        ]
        def diagnostics = new DiagnosticCollector()
        def task = compiler.getTask(null, files, diagnostics, options, null, files.getJavaFileObjectsFromPaths(sources))
        task.processors = [new PercolateProcessor()]

        when:
        def compiled = task.call()

        then:
        0 * _

        expect:
        !compiled
        diagnostics.diagnostics
                .findAll { it.kind == Diagnostic.Kind.ERROR }
                .collect { it.source.toUri().path - directory.resolve('src').toUri().path }
                .sort() == ['first/test/TheMapper.java', 'second/test/TheMapper.java']
    }

    private Path write(final String name, final String content) {
        def file = directory.resolve(name)
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
