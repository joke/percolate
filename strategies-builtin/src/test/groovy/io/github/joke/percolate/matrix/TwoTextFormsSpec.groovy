package io.github.joke.percolate.matrix

import com.google.testing.compile.Compiler
import io.github.joke.percolate.processor.PercolateProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.Processor

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A second form for a type on the processor path is an error that names both forms, in each order of the path. A method
 * of the mapper solves it.
 */
@Tag('integration')
class TwoTextFormsSpec extends Specification {

    private static final String FORMS = 'META-INF/services/io.github.joke.percolate.spi.Extension'

    def 'two forms for Locale are refused, the second one #position'() {
        def errors = errors(first, 'java.util.Locale map(String tag);')

        expect:
        errors.any {
            it.contains('more than one form for the text of Locale') &&
                    it.contains('io.github.joke.percolate.spi.builtins.text.LocaleText') &&
                    it.contains(SecondLocaleText.name)
        }

        where:
        position | first
        'first'  | true
        'last'   | false
    }

    def 'a method of the mapper solves two forms, the second one #position'() {
        expect:
        errors(first, 'java.util.Locale map(String tag); ' +
                'default java.util.Locale parse(String tag) { return java.util.Locale.ROOT; }').empty

        where:
        position | first
        'first'  | true
        'last'   | false
    }

    def 'two forms for int are refused, and no narrower text is parsed instead'() {
        def errors = errors(true, 'int map(String a);', SecondIntText)

        expect:
        errors.any { it.contains('more than one form for the text of int') && it.contains(SecondIntText.name) }
    }

    def 'a #key beside two forms is refused, and the text is not called wrong'() {
        def errors = errors(true, method)

        expect:
        errors.any { it.contains('more than one form for the text of Locale') }
        errors.every { !it.contains('cannot coerce') }

        where:
        key            | method
        'constant'     | '@io.github.joke.percolate.Map(constant = "de") java.util.Locale map();'
        'defaultValue' | '@io.github.joke.percolate.Map(source = "tag", defaultValue = "de") ' +
                'java.util.Locale map(java.util.@org.jspecify.annotations.Nullable Locale tag);'
    }

    private static List<String> errors(final boolean first, final String members, final Class<?> second = SecondLocaleText) {
        def forms = Thread.currentThread().contextClassLoader.getResources(FORMS).toList()
                .collectMany { it.text.readLines() }
        def services = File.createTempFile('forms', '.txt')
        services.deleteOnExit()
        services.text = (first ? [second.name, *forms] : [*forms, second.name]).join('\n')
        def loader = new URLClassLoader(PercolateCompiler.processorPath([]).URLs, ClassLoader.platformClassLoader) {
            @Override
            Enumeration<URL> getResources(final String name) throws IOException {
                name == FORMS ? Collections.enumeration([services.toURI().toURL()]) : super.getResources(name)
            }
        }
        def processor = loader.loadClass(PercolateProcessor.name).newInstance() as Processor
        def source = PercolateCompiler.source('m.M', 'package m;', '@io.github.joke.percolate.Mapper',
                "public interface M { ${members} }")
        Compiler.javac().withProcessors(processor).compile(source).errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }
}
