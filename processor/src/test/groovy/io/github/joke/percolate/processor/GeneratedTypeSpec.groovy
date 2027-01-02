package io.github.joke.percolate.processor

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import io.github.joke.percolate.processor.test.GeneratingProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A type that a different processor generates in the first round is there for the mapper in a later one.
 */
@Tag('integration')
class GeneratedTypeSpec extends Specification {

    def 'a mapper of a generated #reach compiles, with #first first'() {
        def generator = new GeneratingProcessor('test.Generated',
                'package test; public class Generated { public Generated(String name) {} }')
        def percolate = new PercolateProcessor()

        when:
        Compilation compilation = Compiler.javac()
                .withProcessors(first == 'percolate' ? [percolate, generator] : [generator, percolate])
                .compile(
                        PercolateCompiler.source('test.Source',
                                'package test;',
                                'public class Source { public Source getNested() { return this; } ' +
                                        'public String getName() { return "n"; } }'),
                        PercolateCompiler.source('test.Holder',
                                'package test;',
                                'public class Holder { public Holder(Generated nested) {} }'),
                        PercolateCompiler.source('test.TheMapper',
                                'package test;',
                                '@io.github.joke.percolate.Mapper',
                                'public interface TheMapper {',
                                "    @io.github.joke.percolate.Map(target = \"${target}\", source = \"${source}\")",
                                "    ${result} map(Source source);",
                                '}'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.warnings() == []
        compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).contains('new Generated(')

        where:
        [first, row] << [['percolate', 'generator'], [
                ['target', 'Generated', 'name', 'source.name'],
                ['argument of a constructor', 'Holder', 'nested.name', 'source.name'],
        ]].combinations()
        reach = row[0]
        result = row[1]
        target = row[2]
        source = row[3]
    }
}
