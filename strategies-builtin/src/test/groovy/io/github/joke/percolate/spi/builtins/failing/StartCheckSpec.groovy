package io.github.joke.percolate.spi.builtins.failing

import com.google.testing.compile.Compiler
import io.github.joke.percolate.processor.PercolateProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.Processor

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A problem of an extension or of an option is one error before the first mapper. It does not depend on a mapper, and
 * no mapper is generated.
 */
@Tag('integration')
class StartCheckSpec extends Specification {

    private static final String SERVICES = 'META-INF/services/io.github.joke.percolate.spi.Extension'
    private static final String PACKAGE = 'io.github.joke.percolate.spi.builtins.failing'

    def '#problem is one error, and no mapper is generated'() {
        def compilation = compile(extension, options)

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [error]
        compilation.@generatedFiles.empty

        where:
        problem                     | extension                      | options               | error
        'a constructor that throws' | 'ThrowingConstructorExtension' | []                    | "the extension ${PACKAGE}.ThrowingConstructorExtension failed: java.lang.IllegalStateException: broken constructor" as String
        'options that throw'        | 'ThrowingOptionsExtension'     | []                    | "the extension ${PACKAGE}.ThrowingOptionsExtension failed: java.lang.IllegalStateException: broken options" as String
        'no role'                   | 'RolelessExtension'            | []                    | "the extension ${PACKAGE}.RolelessExtension has no role. Implement one of Conversion, RuleStrategy, Accessor, Construction, Sequence, Presence, TextForm, DirectiveReader" as String
        'both kinds'                | 'BothKindsContainer'           | []                    | "the extension ${PACKAGE}.BothKindsContainer is a Sequence and a Presence. A container has one kind" as String
        'a wrong value'             | 'MoneySymbolForm'              | ['-Amoney.symbol=x']  | "the option money.symbol has the value 'x'. It takes code or sign"
    }

    def 'a value that an option of a text form takes is accepted'() {
        def compilation = compile('MoneySymbolForm', ['-Amoney.symbol=sign'])

        expect:
        compilation.errors().empty
        !compilation.@generatedFiles.empty
    }

    private static compile(final String extension, final List<String> options) {
        def registered = Thread.currentThread().contextClassLoader.getResources(SERVICES).toList()
                .collectMany { it.text.readLines() }
        def services = File.createTempFile('extensions', '.txt')
        services.deleteOnExit()
        services.text = [*registered, "${PACKAGE}.${extension}"].join('\n')
        def loader = new URLClassLoader(PercolateCompiler.processorPath([]).URLs, ClassLoader.platformClassLoader) {
            @Override
            Enumeration<URL> getResources(final String name) throws IOException {
                name == SERVICES ? Collections.enumeration([services.toURI().toURL()]) : super.getResources(name)
            }
        }
        def processor = loader.loadClass(PercolateProcessor.name).newInstance() as Processor
        def source = PercolateCompiler.source('m.M', 'package m;', '@io.github.joke.percolate.Mapper',
                'public interface M { Long map(Integer value); }')
        Compiler.javac().withProcessors(processor).withOptions(options).compile(source)
    }
}
