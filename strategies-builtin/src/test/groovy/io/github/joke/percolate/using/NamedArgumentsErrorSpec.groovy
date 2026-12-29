package io.github.joke.percolate.using

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/** What {@code using} without a {@code source} refuses. */
@Tag('integration')
class NamedArgumentsErrorSpec extends Specification {

    private static final List<String> TYPES = [
            'public class A {}',
            'public class B {}',
            'public class Dog {}',
            'public class DogDto extends Dto {}',
            'public class Dto {}',
            'public class Out { public void setV(String v) {} }',
            'public class Node { public void setNext(Node next) {} }',
    ]

    static List<String> errors(final List<String> declarations, final String head = 'interface TheMapper') {
        def sources = (["@Mapper public ${head} { ${declarations.join(' ')} }".toString()] + TYPES).collect { text ->
            def name = (text =~ /(?:class|interface) (\w+)/)[0][1]
            PercolateCompiler.source("m.${name}", 'package m; import io.github.joke.percolate.*;', text)
        }
        PercolateCompiler.compileAll(sources).errors()*.getMessage(Locale.ROOT)
    }

    def 'a method does not call itself by name'() {
        expect:
        def errors = errors(['@Map(using = "map") String map(A a, B b);'])
        errors.size() == 1
        errors.first().contains('using = "map" calls the method itself')
    }

    def 'two methods that name each other are one error that names both'() {
        expect:
        def errors = errors(['@Map(using = "other") String map(A a, B b);', '@Map(using = "map") String other(A a, B b);'])
        errors.size() == 1
        errors.first().contains('map(m.A,m.B), other(m.A,m.B) call each other without an end')
    }

    def 'two methods that name each other for a property are one error'() {
        expect:
        def errors = errors(['@Map(target = "next", using = "other") Node map(A a, B b);',
                             '@Map(target = "next", using = "map") Node other(A a, B b);'])
        errors.size() == 1
        errors.first().contains('call each other without an end')
    }

    def 'branches need one source'() {
        expect:
        def errors = errors(
                ['@MapSubtype(source = DogDto.class, target = Dog.class) @Map(using = "unknown") ' +
                         'public abstract Dog map(Dto dto, A a);',
                 'public Dog unknown(Dto dto, A a) { return new Dog(); }', 'public Dog dog(DogDto dto) { return new Dog(); }'],
                'abstract class TheMapper')
        errors.size() == 1
        errors.first().contains('the branches need one source')
        !errors.first().contains('constant')
    }
}
