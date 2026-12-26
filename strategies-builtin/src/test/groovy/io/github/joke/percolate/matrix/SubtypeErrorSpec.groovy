package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * What is wrong with {@code @MapSubtype} declarations, and where the compiler says it.
 */
@Tag('integration')
class SubtypeErrorSpec extends Specification {

    private static final Map<String, String> TYPES = [
            Pet: 'public interface Pet {}',
            DogDto: 'public class DogDto implements Pet {}',
            CatDto: 'public class CatDto implements Pet {}',
            CarDto: 'public class CarDto {}',
            Box: 'public class Box<T> implements Pet {}',
            Dog: 'public class Dog {}',
            Cat: 'public class Cat {}',
            Hard: 'public class Hard { public Hard(int size) {} }',
            Stone: 'public class Stone { public Stone(int size) {} }',
            Sealed: 'public sealed interface Sealed permits One, Two, Three {}',
            One: 'public final class One implements Sealed {}',
            Two: 'public final class Two implements Sealed {}',
            Three: 'public final class Three implements Sealed {}',
    ]

    static compile(final String mapper, final List<String> options = []) {
        def sources = TYPES.collect { name, body -> PercolateCompiler.source("m.${name}", 'package m;', body) }
        sources << PercolateCompiler.source(
                'm.M',
                'package m;',
                'import io.github.joke.percolate.*;',
                'import io.github.joke.percolate.Map;',
                'import java.util.*;',
                '@Mapper public interface M {',
                mapper,
                '}')
        PercolateCompiler.compileWith(options, sources as javax.tools.JavaFileObject[])
    }

    static List<String> errors(final compilation) {
        compilation.errors()*.getMessage(Locale.ROOT)
    }

    static String branch(final String source, final String target) {
        "@MapSubtype(source = ${source}.class, target = ${target}.class) "
    }

    private static final String METHODS = 'default Dog dog(DogDto d) { return new Dog(); }\n' +
            'default Dog cat(CatDto c) { return new Dog(); }\n' +
            'default Dog other(Pet p) { return new Dog(); }\n'

    def 'a wrong branch is an error: #problem'() {
        def compilation = compile(METHODS + branches + '@Map(source = "pet", using = "other") Dog map(Pet pet);')

        expect:
        errors(compilation).any { it.contains(problem) }

        where:
        branches                                      | problem
        branch('CarDto', 'Dog')                       | 'the source CarDto, which is no subtype of m.Pet'
        branch('Pet', 'Dog')                          | 'the source Pet, which is the source itself'
        branch('DogDto', 'Cat')                       | 'the target Cat, which is neither m.Dog nor a subtype of it'
        branch('DogDto', 'Dog') * 2                   | 'declares the source m.DogDto two times'
        branch('Box', 'Dog')                          | 'a generic class cannot be a branch'
        branch('DogDto', 'int')                       | 'which is no class or interface'
    }

    def 'the branches of a method for a container are declared for one element'() {
        def compilation = compile(METHODS + branch('DogDto', 'Dog') + 'List<Dog> all(List<Pet> pets);')

        expect:
        errors(compilation).any { it.contains('Declare the branches on a method for one element') }
    }

    def 'two parameters and no source for the return value: the branches need one source'() {
        def compilation = compile(METHODS + branch('DogDto', 'Dog') + 'Dog map(Pet pet, Pet second);')

        expect:
        errors(compilation).any { it.contains('the branches need one source') }
    }

    def 'each branch without a conversion is reported'() {
        def compilation = compile('default Object other(Pet p) { return p; }\n' +
                branch('DogDto', 'Hard') + branch('CatDto', 'Stone') +
                '@Map(source = "pet", using = "other") Object map(Pet pet);')

        expect:
        errors(compilation).any { it.contains('no conversion from m.DogDto to m.Hard') }
        errors(compilation).any { it.contains('no conversion from m.CatDto to m.Stone') }
    }

    def 'a missing subtype of a sealed source is named at the method'() {
        def compilation = compile('default Dog one(One o) { return new Dog(); }\n' +
                branch('One', 'Dog') + 'Dog map(Sealed value);', ['--release', '17'])

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('no @MapSubtype covers Two, Three of the sealed type Sealed')
        compilation.errors()[0].lineNumber > 0
    }

    def 'a missing otherwise is an error, also if a different rule could convert the value'() {
        def compilation = compile(METHODS + branch('DogDto', 'DogDto') + 'Pet copy(Pet pet);')

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('can arrive that no @MapSubtype covers: Pet itself')
        errors(compilation)[0].contains('using = "..."')
    }

    def 'an otherwise that no value reaches is an error'() {
        def compilation = compile('default Dog one(One o) { return new Dog(); }\n' +
                'default Dog other(Sealed s) { return new Dog(); }\n' +
                'default Dog two(Two o) { return new Dog(); }\n' +
                'default Dog three(Three o) { return new Dog(); }\n' +
                branch('One', 'Dog') + branch('Two', 'Dog') + branch('Three', 'Dog') +
                '@Map(source = "value", using = "other") Dog map(Sealed value);', ['--release', '17'])

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('no value reaches using = "other"')
    }

    def 'two methods that call each other through their branches are an error'() {
        def compilation = compile(
                'default Dog cat(CatDto c) { return new Dog(); }\n' +
                'default Dog first(Pet p) { return new Dog(); }\n' +
                branch('DogDto', 'Dog') + '@Map(source = "dog", using = "second") Dog viaDog(DogDto dog);\n' +
                branch('DogDto', 'Dog') + '@Map(source = "dog", using = "viaDog") Dog second(DogDto dog);')

        expect:
        errors(compilation)
    }

    def 'a branch that no strategy uses is an error'() {
        def sources = TYPES.collect { name, body -> PercolateCompiler.source("m.${name}", 'package m;', body) }
        sources << PercolateCompiler.source(
                'm.M',
                'package m;',
                'import io.github.joke.percolate.*;',
                '@Mapper public interface M {',
                'default Dog dog(DogDto d) { return new Dog(); }',
                branch('DogDto', 'Dog') + 'Dog map(DogDto pet);',
                '}')

        when:
        def compilation = PercolateCompiler.compileIsolated(
                ['io.github.joke.percolate.spi.builtins.subtype.SubtypeDispatch'], sources)

        then:
        0 * _

        expect:
        errors(compilation).any { it.contains('MapSubtype') }
    }
}
