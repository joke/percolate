package io.github.joke.percolate.spi.builtins.selection

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.Extensions
import io.github.joke.percolate.processor.ProcessorModule
import io.github.joke.percolate.spi.Conversion
import io.github.joke.percolate.spi.RuleStrategy
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.Timeout

import javax.tools.JavaFileObject

import static java.util.concurrent.TimeUnit.MINUTES

/**
 * The order in which the strategies are asked has no effect: all documentation mappers are compiled with the normal and
 * with the reversed list, and the generated code is the same.
 */
@Tag('integration')
class StrategyOrderSpec extends Specification {

    // compiles all documentation mappers two times, which takes about a minute beside the other compile tests
    @Timeout(value = 5, unit = MINUTES)
    def 'the reversed lists of conversions and strategies generate the same code'() {
        SpyStatic(ProcessorModule)
        def sources = documentationMappers()
        def extensions = new Extensions()
        def conversions = extensions.of(Conversion)
        def strategies = extensions.of(RuleStrategy)

        when:
        def normal = PercolateCompiler.compileAll(sources)
        def reversed = PercolateCompiler.compileAll(sources)

        then:
        2 * ProcessorModule.conversions { it instanceof Extensions } >>> [conversions, conversions.reverse()]
        2 * ProcessorModule.ruleStrategies { it instanceof Extensions } >>> [strategies, strategies.reverse()]
        _ * ProcessorModule._
        0 * _

        expect:
        normal.errors().empty
        generated(normal).size() > 20
        generated(reversed) == generated(normal)
    }

    private static List<JavaFileObject> documentationMappers() {
        def files = []
        new File('src/test/java/io/github/joke/percolate/docs').eachFileRecurse { files << it }
        files.findAll { it.name.endsWith('.java') }.collect { JavaFileObjects.forResource(it.toURI().toURL()) }
    }

    private static Map<String, String> generated(final Compilation compilation) {
        compilation.generatedSourceFiles().collectEntries { [it.name, it.getCharContent(true).toString()] }
    }
}
