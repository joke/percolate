package io.github.joke.percolate.processor

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/** Percolate explains an absent source itself, also without the built-in strategies on the processor path. */
@Tag('integration')
class NullContradictionWithoutStrategiesSpec extends Specification {

    def 'a source that can be null for a target that is not @Nullable is explained'() {
        def compilation = PercolateCompiler.compileIsolated(['strategies-builtin'], [
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface M {',
                        '    CharSequence map(@org.jspecify.annotations.Nullable String name);',
                        '}'),
        ])
        def errors = compilation.errors()*.getMessage(Locale.ROOT).join('\n')

        expect:
        errors.contains('can be null, but the target is not @Nullable')
        errors.contains('Make the target @Nullable, declare a defaultValue in @Map, or add a method such as')
    }
}
