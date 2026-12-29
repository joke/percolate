package io.github.joke.percolate.using

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/** The names of the arguments find the candidates of {@code using}, and the types select between them as in Java. */
@Tag('integration')
class OverloadedArgumentsSpec extends Specification {

    private static final String PET = 'public class Pet {}'
    private static final String DUCK = 'public class Duck extends Pet {}'
    private static final String SETTINGS = 'public class Settings {}'
    private static final List<String> TYPES = [PET, DUCK, SETTINGS]

    private static final String CALL = '@Map(using = "label") String convert'

    static String run(final String methods, final String arguments, final List<String> more = [], final String head = '') {
        new MapperRunner().run(
                ["@Mapper${head} public interface TheMapper { ${methods} }".toString()] + TYPES + more,
                'convert', arguments)
    }

    static List<String> errors(final String methods, final List<String> more = [], final String head = '') {
        def sources = (["@Mapper${head} public interface TheMapper { ${methods} }".toString()] + TYPES + more)
                .collect { text ->
                    def name = (text =~ /(?:class|interface) (\w+)/)[0][1]
                    PercolateCompiler.source("m.${name}", 'package m; import io.github.joke.percolate.*;', text)
                }
        PercolateCompiler.compileAll(sources).errors()*.getMessage(Locale.ROOT)
    }

    static String labels(final String... methods) {
        "public class Labels { ${methods.join(' ')} }"
    }

    static String method(final String result, final String... parameters) {
        "default String label(${parameters.join(', ')}) { return \"${result}\"; }"
    }

    def 'the candidates have only names of the mapper method, and Java selects: #cause'() {
        expect:
        run("${CALL}(${parameters}); " + methods, arguments) == expected

        where:
        cause                            | parameters                   | arguments                       | expected  | methods
        'one overload fits'              | 'Pet pet, Settings settings' | 'new Pet(), new Settings()'     | 'one'     |
                method('one', 'Pet pet', 'Settings settings') + method('two', 'Pet pet', 'Duck theme')
        'a more specific overload'       | 'Duck pet, Settings settings' | 'new Duck(), new Settings()'   | 'duck'    |
                method('pet', 'Pet pet', 'Settings settings') + method('duck', 'Duck pet', 'Settings settings')
        'the declared type is general'   | 'Pet pet, Settings settings' | 'new Duck(), new Settings()'    | 'pet'     |
                method('pet', 'Pet pet', 'Settings settings') + method('duck', 'Duck pet', 'Settings settings')
        'the order of the parameters'    | 'Duck pet, Settings settings' | 'new Duck(), new Settings()'   | 'duck'    |
                method('pet', 'Settings settings', 'Pet pet') + method('duck', 'Duck pet', 'Settings settings')
        'a primitive one is widened'     | 'int count, Settings settings' | '1, new Settings()'           | 'long'    |
                method('long', 'long count', 'Settings settings') + method('object', 'Object count', 'Settings settings')
        'only one has a conversion'      | 'int count, Settings settings' | '1, new Settings()'           | 'text'    |
                method('text', 'String count', 'Settings settings') + method('duck', 'Duck count', 'Settings settings')
    }

    def 'an inherited overload is a candidate too'() {
        def parent = 'public interface Base { ' + method('duck', 'Duck pet', 'Settings settings') + ' }'

        expect:
        new MapperRunner().run(
                ["@Mapper public interface TheMapper extends Base { ${CALL}(Duck pet, Settings settings); " +
                        method('pet', 'Pet pet', 'Settings settings') + ' }', parent] + TYPES,
                'convert', 'new Duck(), new Settings()') == 'duck'
    }

    def 'methods of used types are candidates too: #cause'() {
        expect:
        run("${CALL}(${parameters}); " + methods, arguments, more, head) == expected

        where:
        cause                        | parameters                    | arguments                     | expected | head | methods | more
        'only a used type fits'      | 'Pet pet, Settings settings'  | 'new Pet(), new Settings()'   | 'used'   | '(uses = Labels.class)' |
                method('own', 'Pet pet', 'Duck theme') |
                [labels('public String label(Pet pet, Settings settings) { return "used"; }')]
        'a more specific used one'   | 'Duck pet, Settings settings' | 'new Duck(), new Settings()'  | 'used'   | '(uses = Labels.class)' |
                method('pet', 'Pet pet', 'Settings settings') |
                [labels('public String label(Duck pet, Settings settings) { return "used"; }')]
        'equal types of the mapper'  | 'Pet pet, Settings settings'  | 'new Pet(), new Settings()'   | 'own'    | '(uses = Labels.class)' |
                method('own', 'Pet pet', 'Settings settings') |
                [labels('public String label(Pet pet, Settings settings) { return "used"; }')]
        'the first of two used ones' | 'Pet pet, Settings settings'  | 'new Pet(), new Settings()'   | 'used'   |
                '(uses = {Labels.class, Other.class})' | '' |
                [labels('public String label(Pet pet, Settings settings) { return "used"; }'),
                 'public class Other { public String label(Pet pet, Settings settings) { return "other"; } }']
    }

    def 'a used type that a container injects is examined too'() {
        def component = 'package org.springframework.stereotype; public @interface Component {}'
        def sources = [
                PercolateCompiler.source('org.springframework.stereotype.Component', component),
                PercolateCompiler.source('m.TheMapper', 'package m; @io.github.joke.percolate.Mapper(uses = Labels.class) ' +
                        'public interface TheMapper { @io.github.joke.percolate.Map(using = "label") ' +
                        'String convert(Duck pet, Settings settings); ' + method('pet', 'Pet pet', 'Settings settings') + ' }'),
                PercolateCompiler.source('m.Labels', 'package m; ' +
                        labels('public String label(Duck pet, Settings settings) { return "used"; }')),
                PercolateCompiler.source('m.Pet', 'package m; ' + PET),
                PercolateCompiler.source('m.Duck', 'package m; ' + DUCK),
                PercolateCompiler.source('m.Settings', 'package m; ' + SETTINGS),
        ]

        when:
        def compilation = PercolateCompiler.compileWith(['-Apercolate.component.model=spring'], sources as JavaFileObject[])

        then:
        0 * _

        expect:
        compilation.status() == Compilation.Status.SUCCESS
        compilation.generatedSourceFile('m.TheMapperImpl').get().getCharContent(false).toString()
                .contains('return this.labels.label(pet, settings);')
    }

    def 'an ambiguity names both methods: #cause'() {
        expect:
        def errors = errors("${CALL}(Duck pet, Settings settings); " + methods)
        errors.size() == 1
        errors.first().contains('ambiguous method: using = "label"')
        errors.first().contains(first)
        errors.first().contains(second)
        errors.first().contains(why)

        where:
        cause                      | first                       | second                                  | why | methods
        'different sets'           | 'label(m.Duck)'             | 'label(m.Duck,m.Settings)'              | 'which take different parameters' |
                method('a', 'Duck pet') + method('b', 'Duck pet', 'Settings settings')
        'none is most specific'    | 'label(m.Duck,java.lang.Object)' | 'label(m.Pet,m.Settings)'          | 'neither is more specific' |
                method('a', 'Duck pet', 'Object settings') + method('b', 'Pet pet', 'Settings settings')
    }

    def 'the selected overload decides the type of an overloaded setter'() {
        def bean = 'public class Bean { String out = "-"; public void setV(String v) { out = "string " + v; } ' +
                'public void setV(Integer v) { out = "integer " + v; } public String toString() { return out; } }'

        expect:
        run('@Map(target = "v", using = "label") Bean convert(Duck pet); ' +
                'default String label(Pet pet) { return "pet"; } default Integer label(Duck pet) { return 2; }',
                'new Duck()', [bean]) == 'integer 2'
    }
}
