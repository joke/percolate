package io.github.joke.percolate.diagnostics

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.Diagnostic

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Each error that a declaration or a missing conversion causes, with its complete text. The texts use the names and the
 * types that the author wrote, and each cause is reported exactly one time.
 */
@Tag('integration')
class AuthorDiagnosticsSpec extends Specification {

    private static final List<String> TYPES = [
            'class Address { public String getZip() { return "z"; } public String getCity() { return "c"; } }',
            'class Person { public String getName() { return "n"; } public int getAge() { return 1; } ' +
                    'public Address getAddress() { return new Address(); } ' +
                    'public java.util.List<Address> getHomes() { return java.util.List.of(); } }',
            'class Human { String name; int agee; public Human(String name, int age) {} }',
            'class Bean { public void setName(String name) {} public void setVersion(String v) {} ' +
                    'public void setNote(String n) {} }',
            'class Order { public Order(String id) {} public void setNote(String note) {} }',
            'class Two { Two(String a) {} Two(String a, String b) {} }',
            'interface Face { String getName(); }',
            'class Zip { public Zip(String zip, String city) {} }',
            'class Home { public Home(Zip address) {} }',
            'enum Kind { ONE, TWO }',
            'enum Other { ONE, TWO }',
            'enum Color { RED }',
            'class Paint { public Paint(Color color) {} }',
            'class Item { public Item(String name) {} public String getName() { return "n"; } }',
    ]

    def 'the error of #cause'() {
        expect:
        errors(methods) == [expected]

        where:
        cause                         | methods                                                                                  | expected
        'a misspelled source'         | ['@Map(target = "name", source = "person.nmae") Item map(Person person);']               | "map(test.Person): the source 'person.nmae' does not exist. Person has the properties name, age, address, homes. Did you mean 'person.name'?"
        'a misspelled target'         | ['@Map(target = "name", source = "person.name") @Map(target = "agee", source = "person.age") Human map(Person person);'] | "map(test.Person): the target 'agee' does not exist: Human has no property 'agee'. Human has the properties name, age. Did you mean 'age'?"
        'a missing parameter name'    | ['@Map(target = "name", source = "name") Item map(Person person);']                      | "map(test.Person): the source 'name' does not exist. A source starts with a parameter: person. Did you mean 'person.name'?"
        'a target and a part of it'   | ['@Map(target = "address", source = "person.address") @Map(target = "address.zip", source = "person.name") Home map(Person person);'] | "map(test.Person): the target 'address' and its part 'address.zip' are both declared. Remove one of them"
        'a path into a target list'   | ['@Map(target = "name", source = "person.name") java.util.List<Item> map(Person person);'] | "map(test.Person): the target 'name' is a property of one element of java.util.List<test.Item>, and a path cannot go into a sequence. Declare this @Map on a method that creates one element"
        'a list from a list'          | ['@Map(target = "name", source = "persons.name") java.util.List<Item> map(java.util.List<Person> persons);'] | "map(java.util.List<test.Person>): the target 'name' is a property of one element of java.util.List<test.Item>, and a path cannot go into a sequence. Declare this @Map on a method that creates one element"
        'a misspelled parameter'      | ['@Map(target = "name", source = "persn.name") Item map(Person person);']                | "map(test.Person): the source 'persn.name' does not exist. A source starts with a parameter: person. Did you mean 'person.name'?"
        'a target that is no path'    | ['@Map(target = "name.", source = "person.name") Item map(Person person);']              | "map(test.Person): the target 'name.' is not a path. A path is names with a dot between them"
        'a path into a source list'   | ['@Map(target = "name", source = "person.homes.zip") Item map(Person person);']          | "map(test.Person): the source 'person.homes.zip' continues after 'person.homes', which is a java.util.List<test.Address>. A path cannot go into a sequence. Read 'person.homes', and add a method that converts one element"
        'an empty segment'            | ['@Map(target = "name", source = "person..name") Item map(Person person);']              | "map(test.Person): the source 'person..name' is not a path. A path is names with a dot between them"
        'a forgotten property'        | ['@Map(target = "name", source = "person.name") Bean map(Person person);']               | "map(test.Person): nothing sets 'version', 'note' of Bean. Add @Map(target = \"version\", ...) and one for each other name, or keep the default of the class with @Ignore(target = {\"version\", \"note\"})"
        'an unknown ignored name'       | ['@Map(target = "id", source = "person.name") @Ignore(target = {"note", "nope"}) Order map(Person person);'] | "map(test.Person): @Ignore names 'nope': the target 'nope' does not exist: Order has no property 'nope'. Order has the properties id, note. Did you mean 'note'?"
        'an ignored parameter'        | ['@Map(target = "note", source = "person.name") @Ignore(target = "id") Order map(Person person);'] | "map(test.Person): @Ignore names 'id', and Order cannot be created without it. Add @Map(target = \"id\", ...) and remove it from @Ignore"
        'an ignored bound property'   | ['@Map(target = "id", source = "person.name") @Map(target = "note", source = "person.name") @Ignore(target = "note") Order map(Person person);'] | "map(test.Person): @Ignore names 'note', which has a @Map or a @MapAll too. Remove one of them"
        'two constructors'            | ['@Map(target = "a", source = "person.name") Two map(Person person);'] | 'map(test.Person): percolate cannot create test.Two: Two has more than one constructor: Two(java.lang.String) and Two(java.lang.String, java.lang.String). Add a method of your own that creates it'
        'a class without a form'      | ['@Map(target = "name", source = "person.name") Face map(Person person);']               | "map(test.Person): percolate cannot create test.Face: it is an interface without a builder. Add a method of your own that creates it, and remove 'name'"
        'an unknown source constant'  | ['@MapEnum(source = "NOPE", target = "ONE") Other map(Kind kind);'] | 'map(test.Kind): @MapEnum names NOPE, and Kind has no such constant. It has ONE, TWO'
        'an unknown target constant'  | ['@MapEnum(source = "ONE", target = "NOPE") Other map(Kind kind);'] | 'map(test.Kind): @MapEnum names NOPE, and Other has no such constant. It has ONE, TWO'
        'a second override'           | ['@MapEnum(source = "ONE", target = "ONE") @MapEnum(source = "ONE", target = "TWO") Other map(Kind kind);'] | 'map(test.Kind): @MapEnum declares the source constant ONE two times. Remove one of them'
        'an override without an enum' | ['@MapEnum(source = "ONE", target = "ONE") @Map(target = "name", source = "item.name") Item map(Item item);'] | "map(test.Item): '@MapEnum' has no effect on the return value. Remove it"
        'a missing conversion'        | ['@Map(target = "color", source = "person.age") Paint map(Person person);']              | "map(test.Person): no conversion from int to test.Color for the target 'color' (source 'person.age'). Add a method such as 'test.Color convert(int source)'"
        'a missing element conversion' | ['java.util.List<Paint> map(java.util.List<Person> persons);']                          | "map(java.util.List<test.Person>): no conversion from test.Person to test.Paint for an element of the return value. Add a method such as 'test.Paint convert(test.Person source)'. Name 'color' of test.Paint with @Map"
    }

    def 'two methods with two broken properties each give four errors at their methods'() {
        when:
        def compilation = compile([
                '@Map(target = "name", source = "a.nmae") @Map(target = "age", source = "a.ag") Human first(Person a);',
                '@Map(target = "name", source = "b.nom") @Map(target = "age", source = "b.old") Human second(Person b);'])

        then:
        0 * _

        expect:
        compilation.errors().size() == 4
        compilation.errors()*.lineNumber.toSet().size() == 2
        compilation.errors().every { it.lineNumber != Diagnostic.NOPOS }
    }

    def 'a method with a wrong name does not hide the missing conversion of a different method'() {
        when:
        def found = errors([
                '@Map(target = "name", source = "a.nmae") Item first(Person a);',
                '@Map(target = "color", source = "b.age") Paint second(Person b);'])

        then:
        0 * _

        expect:
        found.size() == 2
        found.any { it.startsWith("first(test.Person): the source 'a.nmae' does not exist") }
        found.any { it.startsWith('second(test.Person): no conversion from int to test.Color') }
    }

    def 'an option without an effect does not hide the other errors'() {
        when:
        def found = errors([
                '@Map(target = "name", source = "a.name", format = "x") Item first(Person a);',
                '@Map(target = "color", source = "b.age") Paint second(Person b);',
                '@MapEnum(source = "NOPE", target = "ONE") Other third(Kind kind);'])

        then:
        0 * _

        expect:
        found.size() == 3
        found.any { it == "first(test.Person): 'format' has no effect on 'name'. Remove it" }
        found.any { it.startsWith('second(test.Person): no conversion from int to test.Color') }
        found.any { it.startsWith('third(test.Kind): @MapEnum names NOPE') }
    }

    def 'a rejected declaration does not hide a wrong name of the same method'() {
        when:
        def found = errors([
                '@Map(target = "version") @Map(target = "nme", source = "person.name") Bean map(Person person);'])

        then:
        0 * _

        expect:
        found.size() == 2
        found.any { it.contains("@Map must declare a 'source' or a 'constant'") }
        found.any { it.startsWith("map(test.Person): the target 'nme' does not exist") }
    }

    private static List<String> errors(final List<String> methods) {
        compile(methods).errors().collect { summary(it.getMessage(null)) }
    }

    private static Compilation compile(final List<String> methods) {
        def lines = [
                'package test;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.MapEnum;',
                'import io.github.joke.percolate.Mapper;',
                'import io.github.joke.percolate.Ignore;',
                '@org.jspecify.annotations.NullMarked @Mapper',
                'interface TheMapper {',
                *methods,
                '}',
                *TYPES]
        PercolateCompiler.compile(JavaFileObjects.forSourceLines('test.TheMapper', lines as String[]))
    }
}
