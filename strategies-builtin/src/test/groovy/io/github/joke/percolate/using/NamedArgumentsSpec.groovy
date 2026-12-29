package io.github.joke.percolate.using

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/** {@code using} without a {@code source} calls the method with the parameters of the mapper method by their names. */
@Tag('integration')
class NamedArgumentsSpec extends Specification {

    private static final String ACCOUNT = 'public class Account { public String toString() { return "account"; } }'
    private static final String SETTINGS = 'public class Settings { public String toString() { return "settings"; } }'
    private static final String PERSON = 'public class Person { final String n; public Person(String n) { this.n = n; } ' +
            'public String toString() { return n; } }'
    private static final String VIEW = 'public class View { String out = "-"; public void setLabel(String v) { out = v; } ' +
            'public String toString() { return out; } }'

    static String mapper(final String body) {
        '@Mapper public interface TheMapper { ' + body + ' }'
    }

    static String run(final String body, final String arguments) {
        new MapperRunner().run([mapper(body), ACCOUNT, SETTINGS, PERSON, VIEW], 'convert', arguments)
    }

    static Compilation compile(final String body) {
        PercolateCompiler.compileAll(
                [mapper(body), ACCOUNT, SETTINGS, VIEW].collect { text ->
                    def name = (text =~ /(?:class|interface) (\w+)/)[0][1]
                    PercolateCompiler.source("m.${name}", 'package m; import io.github.joke.percolate.*;', text)
                })
    }

    def 'each parameter gets the parameter with its name: #cause'() {
        expect:
        run('@Map(target = "label", using = "label") View convert(' + parameters + '); ' + method, arguments) == expected

        where:
        cause                    | parameters                           | method                                                                                     | arguments                                  | expected
        'two parameters'         | 'Account account, Settings settings' | 'default String label(Account account, Settings settings) { return account + " " + settings; }' | 'new Account(), new Settings()'            | 'account settings'
        'a different order'      | 'Account account, Settings settings' | 'default String label(Settings settings, Account account) { return settings + " " + account; }' | 'new Account(), new Settings()'            | 'settings account'
        'two of the same type'   | 'Person buyer, Person seller'        | 'default String label(Person seller, Person buyer) { return seller + " " + buyer; }'           | 'new Person("b"), new Person("s")'         | 's b'
        'not all parameters'     | 'Account account, Settings settings' | 'default String label(Settings settings) { return "only " + settings; }'                       | 'new Account(), new Settings()'            | 'only settings'
        'an ambient one in both' | 'Account account, @io.github.joke.percolate.Ambient java.util.Locale locale' | 'default String label(Account account, @io.github.joke.percolate.Ambient java.util.Locale locale) { return account + " " + locale; }' | 'new Account(), java.util.Locale.ROOT' | 'account '
        'an ambient source'      | 'Account account, @io.github.joke.percolate.Ambient("currency") String code' | 'default String label(Account account, String code) { return account + " " + code; }' | 'new Account(), "EUR"' | 'account EUR'
        'one is converted'       | 'int id, Settings settings'          | 'default String label(String id, Settings settings) { return id + " " + settings; }'           | '7, new Settings()'                        | '7 settings'
    }

    def 'the return value and a nested target get the arguments too: #cause'() {
        expect:
        run(body, 'new Account(), new Settings()') == expected

        where:
        cause               | expected           | body
        'the return value'  | 'account settings' | '@Map(using = "label") String convert(Account account, Settings settings); ' +
                'default String label(Account account, Settings settings) { return account + " " + settings; }'
        'a converted result' | '7'               | '@Map(target = "label", using = "count") View convert(Account account, Settings settings); ' +
                'default int count(Account account) { return 7; }'
    }

    def 'a nested target gets the arguments of the mapper method'() {
        def header = 'public class Header { String title = "-"; public void setTitle(String v) { title = v; } }'
        def page = 'public class Page { private Header header; public void setHeader(Header v) { header = v; } ' +
                'public String toString() { return header.title; } }'

        expect:
        new MapperRunner().run(
                [mapper('@Map(target = "header.title", using = "label") ' +
                        'Page convert(Account account, Settings settings); ' +
                        'default String label(Account account, Settings settings) { return account + " " + settings; }'),
                 ACCOUNT, SETTINGS, header, page],
                'convert', 'new Account(), new Settings()') == 'account settings'
    }

    def 'a method of a used type gets them'() {
        def used = 'public class Labels { public String label(Settings settings, Account account) { return "used " + account; } }'

        expect:
        new MapperRunner().run(
                ['@Mapper(uses = Labels.class) public interface TheMapper { @Map(target = "label", using = "label") ' +
                        'View convert(Account account, Settings settings); }', ACCOUNT, SETTINGS, VIEW, used],
                'convert', 'new Account(), new Settings()') == 'used account'
    }

    def 'the list of the source is given as it is'() {
        def compilation = compile('@Map(using = "same") boolean convert(java.util.List<Account> items, Settings settings); ' +
                'default boolean same(java.util.List<Account> items, Settings settings) { return true; }')

        expect:
        compilation.status() == Compilation.Status.SUCCESS
        compilation.generatedSourceFile('m.TheMapperImpl').get().getCharContent(false).toString()
                .contains('return this.same(items, settings);')
    }

    def 'a nullable argument for a nullable parameter is given'() {
        expect:
        run('@Map(using = "label") String convert(Account account, ' +
                '@org.jspecify.annotations.Nullable Settings settings); ' +
                'default String label(Account account, @org.jspecify.annotations.Nullable Settings settings) ' +
                '{ return account + " " + settings; }', 'new Account(), null') == 'account null'
    }

    def 'an argument that cannot be given is an error: #cause'() {
        expect:
        def compilation = compile('@Map(target = "label", using = "label") View convert(' + parameters + '); ' + method)
        compilation.status() == Compilation.Status.FAILURE
        compilation.errors()*.getMessage(Locale.ROOT).join('\n').contains(expected)

        where:
        cause                       | parameters                                          | method                                                             | expected
        'a null for a non-null one' | 'Account account, @org.jspecify.annotations.Nullable Settings settings' | 'default String label(Account account, Settings settings) { return ""; }' | 'settings'
        'no conversion'             | 'Account account, Settings settings'                | 'default String label(Account account, Integer settings) { return ""; }' | 'settings'
        'no mapped parameter'       | 'Account account'                                   | 'default String label(@io.github.joke.percolate.Ambient Settings s) { return ""; }' | 'at least one mapped parameter'
        'no equal name'             | 'Account account, Settings settings'                | 'default String label(Account account, Settings setings) { return ""; }' | 'setings'
    }

    def 'an option requires a source: #option'() {
        expect:
        def compilation = compile(
                '@Map(target = "label", using = "label", ' + option + ' = "UTC") View convert(Account account); ' +
                        'default String label(Account account) { return ""; }')
        compilation.status() == Compilation.Status.FAILURE
        compilation.errors()*.getMessage(Locale.ROOT).join('\n').contains("@Map '" + option + "' requires a 'source'")

        where:
        option << ['defaultValue', 'format', 'zone']
    }
}
