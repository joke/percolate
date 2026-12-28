package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/** What two supertypes declare with {@code @MapSubtype} must be equal. */
@Tag('integration')
class SubtypeDeclarationSpec extends Specification {

    def 'two supertypes with different branches are an error'() {
        def compilation = PercolateCompiler.compile(
                type('Animal', 'public class Animal {}'),
                type('Dog', 'public class Dog extends Animal {}'),
                type('Cat', 'public class Cat extends Animal {}'),
                type('Dogs', 'public interface Dogs {',
                        '@io.github.joke.percolate.MapSubtype(source = Dog.class, target = Dog.class)',
                        'Animal copy(Animal animal); }'),
                type('Cats', 'public interface Cats {',
                        '@io.github.joke.percolate.MapSubtype(source = Cat.class, target = Cat.class)',
                        'Animal copy(Animal animal); }'),
                type('TheMapper', '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper extends Dogs, Cats {}'))

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }.any { it.contains('two supertypes') }
    }

    private static type(final String name, final String... lines) {
        PercolateCompiler.source("m.${name}", ['package m;', *lines] as String[])
    }
}
