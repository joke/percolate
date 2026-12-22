package io.github.joke.percolate.processor

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import io.github.joke.percolate.processor.test.OriginRecordingProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * Gradle's {@code isolating} category requires exactly one originating element for each file the processor writes.
 */
@Tag('integration')
class OriginatingElementsSpec extends Specification {

    OriginRecordingProcessor processor = new OriginRecordingProcessor()

    def 'a generated mapper names its mapper type as its one originating element'() {
        when:
        Compilation compilation = compile([], mapper('First'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        processor.origins == ['examples.FirstImpl': ['examples.First']]
    }

    def 'two mappers in one compilation each name only their own mapper type'() {
        when:
        Compilation compilation = compile([], mapper('First'), mapper('Second'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        processor.origins == [
                'examples.FirstImpl' : ['examples.First'],
                'examples.SecondImpl': ['examples.Second'],
        ]
    }

    def 'each debug graph names its mapper type as its one originating element'() {
        when:
        Compilation compilation = compile(['-Apercolate.debug.graphs=true'], mapper('First'))
        def graphs = processor.origins.findAll { name, elements -> name.endsWith('.dot') }

        then:
        0 * _

        expect:
        compilation.errors().empty
        graphs
        graphs.values().every { it == ['examples.First'] }
    }

    private static JavaFileObject mapper(String name) {
        PercolateCompiler.source(
                "examples.${name}",
                'package examples;',
                '',
                '@io.github.joke.percolate.Mapper',
                "public interface ${name} {",
                '    @io.github.joke.percolate.Map(target = "name", source = "in.name")',
                "    ${name}Target map(${name}Source in);",
                '',
                "    final class ${name}Source {",
                '        public String getName() { return "name"; }',
                '    }',
                '',
                "    final class ${name}Target {",
                "        public ${name}Target(String name) {}",
                '    }',
                '}')
    }

    private Compilation compile(List<String> options, JavaFileObject... sources) {
        Compiler.javac().withProcessors(processor).withOptions(options).compile(sources)
    }
}
