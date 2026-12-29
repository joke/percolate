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

    def 'a parameter without an equal name is an error: #cause'() {
        expect:
        def errors = errors(['@Map(target = "v", using = "label") Out map(' + parameters + ');', method])
        errors.size() == 1
        expected.every { errors.first().contains(it) }

        where:
        cause           | parameters  | method                                              | expected
        'misspelled'    | 'A a, B b'  | 'default String label(A a, B bee) { return ""; }'   | ["'bee'", "The mapper method has 'a' and 'b'"]
        'similar'       | 'A first, B second' | 'default String label(A first, B secnd) { return ""; }' | ["'secnd'", "Rename the parameter 'secnd' to 'second'"]
        'one parameter' | 'A person'  | 'default String label(A p) { return ""; }'          | ["'p'", 'Declare source = "person" in @Map']
    }

    def 'a method with several parameters and a source proposes to remove the source'() {
        expect:
        def errors = errors(['@Map(target = "v", source = "a", using = "label") Out map(A a, B b);',
                             'default String label(A a, B b) { return ""; }'])
        errors.size() == 1
        errors.first().contains('must have exactly one mapped parameter')
        errors.first().contains('Remove source from @Map')
    }

    def 'the source is to be removed with the options that need it: #option'() {
        expect:
        def errors = errors(['@Map(target = "v", source = "a", ' + option + ', using = "label") Out map(A a, B b);',
                             'default String label(A a, B b) { return ""; }'])
        errors.size() == 1
        errors.first().contains('Remove source and the options that need it from @Map')

        where:
        option << ['format = "x"', 'defaultValue = "x"']
    }

    def 'no advice to remove the source if that gives an error again: #cause'() {
        expect:
        def errors = errors(declarations)
        errors.every { !it.contains('Remove source') }

        where:
        cause                       | declarations
        'the generated method'      | ['@Map(source = "a", using = "map") String map(A a, B b);']
        'two sets of parameters'    | ['@Map(target = "v", source = "a", using = "label") Out map(A a, B b, A c);',
                                       'default String label(A a, B b) { return ""; }',
                                       'default String label(A a, A c) { return ""; }']
        'a method that takes a source' | ['@Map(target = "v", source = "a", using = "label") Out map(A a, @Ambient B b);',
                                       'default @org.jspecify.annotations.Nullable String label(A a, @Ambient B b) { return ""; }']
    }

    def 'unknown names never connect two methods: #cause'() {
        def base = 'public interface Base { @io.github.joke.percolate.Map(target = "v", using = "label") m.Out map(' +
                mapped + '); }'
        def labels = 'public class Labels { public String label(' + called + ') { return ""; } }'
        def library = [PercolateCompiler.source('m.Labels', 'package m;', labels)]
        def sources = [PercolateCompiler.source('m.TheMapper',
                'package m; @io.github.joke.percolate.Mapper(uses = Labels.class) public interface TheMapper ' +
                        'extends Base {}')]
        def compiled = [PercolateCompiler.source('m.Base', 'package m;', base), *library] +
                TYPES.collect { text ->
                    def name = (text =~ /class (\w+)/)[0][1]
                    PercolateCompiler.source("m.${name}", 'package m;', text)
                }

        when:
        def errors = PercolateCompiler.compileAgainst([], compiled, sources).errors()*.getMessage(Locale.ROOT)

        then:
        0 * _

        expect:
        errors.size() == 1
        errors.first().contains('does not contain the parameter names')
        errors.first().contains('-parameters')
        errors.first().contains('Declare a source in @Map') == proposed

        where:
        cause            | mapped       | called       | proposed
        'two arguments'  | 'm.A a, m.B b' | 'A a, B b' | false
        'one argument'   | 'm.A a'      | 'A a'        | true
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
