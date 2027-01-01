package io.github.joke.percolate.builtins.selection

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.Extensions
import io.github.joke.percolate.processor.ProcessorModule
import io.github.joke.percolate.spi.accessor.Accessor
import io.github.joke.percolate.spi.construction.Construction
import io.github.joke.percolate.spi.container.Container
import io.github.joke.percolate.spi.conversion.Conversion
import io.github.joke.percolate.spi.directive.DirectiveReader
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.conversion.TextForm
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
    def 'the reversed lists of each role generate the same code'() {
        SpyStatic(ProcessorModule)
        def sources = documentationMappers()
        def extensions = new Extensions()
        def reversing = false
        def ordered = { Class role -> reversing ? extensions.of(role).reverse() : extensions.of(role) }

        when:
        def normal = PercolateCompiler.compileAll(sources)
        reversing = true
        def reversed = PercolateCompiler.compileAll(sources)

        then:
        (2.._) * ProcessorModule.conversions { it instanceof Extensions } >> { ordered(Conversion) }
        (2.._) * ProcessorModule.ruleStrategies { it instanceof Extensions } >> { ordered(RuleStrategy) }
        (2.._) * ProcessorModule.constructions { it instanceof Extensions } >> { ordered(Construction) }
        (2.._) * ProcessorModule.accessors { it instanceof Extensions } >> { ordered(Accessor) }
        (2.._) * ProcessorModule.containers { it instanceof Extensions } >> { ordered(Container) }
        (2.._) * ProcessorModule.textForms { it instanceof Extensions } >> { ordered(TextForm) }
        (2.._) * ProcessorModule.directiveReaders { it instanceof Extensions } >> { ordered(DirectiveReader) }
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
