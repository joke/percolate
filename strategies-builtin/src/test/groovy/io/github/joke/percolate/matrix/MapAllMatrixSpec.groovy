package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * What a mapper with {@code @MapAll} returns. Where a row has a twin with one {@code @Map} for each property, both
 * expect the same value.
 */
@Tag('integration')
class MapAllMatrixSpec extends Specification {

    private static final String PERSON = 'public class Person { ' +
            'public String getName() { return "ann"; } public int getAge() { return 7; } ' +
            'public String getNickname() { return "nan"; } }'

    private static final String TEXT = 'public String toString() { return name + " " + age; } }'

    private static final Map<String, String> FORMS = [
            'a record': 'public record Human(String name, Long age) { ' +
                    'public String toString() { return name + " " + age; } }',
            'a constructor': 'public class Human { final String name; final Long age; ' +
                    'public Human(String name, Long age) { this.name = name; this.age = age; } ' + TEXT,
            'a builder': 'public class Human { String name; Long age; public static Builder builder() ' +
                    '{ return new Builder(); } public static class Builder { private final Human human = new Human(); ' +
                    'public Builder name(String name) { human.name = name; return this; } ' +
                    'public Builder age(Long age) { human.age = age; return this; } ' +
                    'public Human build() { return human; } } ' + TEXT,
            'a constructor and a setter': 'public class Human { final String name; Long age; ' +
                    'public Human(String name) { this.name = name; } public void setAge(Long age) { this.age = age; } ' +
                    TEXT,
            'a bean': 'public class Human { String name; Long age; public void setName(String name) { this.name = name; } ' +
                    'public void setAge(Long age) { this.age = age; } ' + TEXT,
    ]

    private static final String NAME = '@Map(target = "name", source = "person.name") '
    private static final String AGE = '@Map(target = "age", source = "person.age") '

    private static final String ALL = '@MapAll(source = "person") '

    private static final List<String> OWNERS = [
            'public class Customer { public String getId() { return "c"; } public String getName() { return "carl"; } ' +
                    'public Address getAddress() { return new Address(); } }',
            'public class Address { public String getId() { return "a"; } public String getCity() { return "rome"; } }',
    ]

    private static final String VIEW = 'public record View(String id, String name, String city) {}'

    private static final String BOTH = '@MapAll(source = "customer") @MapAll(source = "address") '
    private static final String SWAPPED = '@MapAll(source = "address") @MapAll(source = "customer") '
    private static final String PARAMETERS = ' View map(Customer customer, Address address);'

    def 'the properties of #form have the same values as with #declarations'() {
        expect:
        run([mapper(declarations + 'Human map(Person person);'), PERSON, FORMS[form]], 'new Person()') == expected

        where:
        [form, row] << [FORMS.keySet(), [
                ['a mapping of all equal names', ALL, 'ann 7'],
                ['a declaration for each property', NAME + AGE, 'ann 7'],
                ['a different source for one property',
                 ALL + '@Map(target = "name", source = "person.nickname") ', 'nan 7'],
        ]].combinations()
        declarations = row[1]
        expected = row[2]
    }

    def 'an ignored property keeps its default, also beside a mapping of all equal names'() {
        def human = 'public class Human { String name = "none"; Long age; ' +
                'public void setName(String name) { this.name = name; } public void setAge(Long age) { this.age = age; } ' +
                TEXT

        expect:
        run([mapper(ALL + '@Ignore(target = "name") Human map(Person person);'), PERSON, human], 'new Person()') == 'none 7'
    }

    def 'a nested target has its own source'() {
        def customer = 'public class Customer { public String getName() { return "carl"; } ' +
                'public Address getAddress() { return new Address("own"); } }'
        def address = 'public record Address(String city) { public String getCity() { return city; } }'
        def place = 'public record Place(String city) {}'
        def order = 'public record Order(String name, Place address) {}'
        def method = '@MapAll(source = "customer") @MapAll(target = "address", source = "address") ' +
                'Order map(Customer customer, Address address);'

        expect:
        run([mapper(method), customer, address, place, order], 'new Customer(), new Address("given")') ==
                'Order[name=carl, address=Place[city=given]]'
    }

    def 'two sources give the properties of both, if no open property is in both'() {
        def view = 'public record View(String name, String city) {}'

        expect:
        run([mapper(BOTH + PARAMETERS), view] + OWNERS, 'new Customer(), new Address()') == 'View[name=carl, city=rome]'
    }

    def 'two sources with #declarations give #expected'() {
        expect:
        run([mapper(declarations + PARAMETERS), VIEW] + OWNERS, 'new Customer(), new Address()') == expected

        where:
        declarations                                        | expected
        BOTH                                                | REFUSED
        SWAPPED                                             | REFUSED
        BOTH + '@Map(target = "id", source = "address.id") ' | 'View[id=a, name=carl, city=rome]'
        SWAPPED + '@Map(target = "id", source = "address.id") ' | 'View[id=a, name=carl, city=rome]'
    }

    def 'two paths of one parameter fill one object'() {
        def view = 'public record View(String name, String city) {}'
        def method = '@MapAll(source = "customer") @MapAll(source = "customer.address") View map(Customer customer);'

        expect:
        run([mapper(method), view] + OWNERS, 'new Customer()') == 'View[name=carl, city=rome]'
    }

    def 'a source with a value that can be absent gives a property that can be absent: #argument'() {
        def owner = 'public class Owner { public @Nullable Address getAddress() { return ' + argument + '; } }'
        def view = 'public record View(@Nullable String city) {}'
        def method = '@MapAll(source = "owner.address") View map(Owner owner);'

        expect:
        run([mapper(method), owner, view, OWNERS[1]], 'new Owner()') == expected

        where:
        argument        | expected
        'new Address()' | 'View[city=rome]'
        'null'          | 'View[city=null]'
    }

    def 'with branches, a mapping of all equal names applies to a value without a branch: #argument'() {
        def method = '@MapSubtype(source = Dog.class, target = Pet.class) ' +
                '@MapAll(source = "animal") Pet map(Animal animal); ' +
                '@Map(target = "name", constant = "dog") Pet dog(Dog dog);'
        def animal = 'public class Animal { public String getName() { return "animal"; } }'
        def dog = 'public class Dog extends Animal {}'
        def pet = 'public record Pet(String name) {}'

        expect:
        run([mapper(method), animal, dog, pet], argument) == expected

        where:
        argument       | expected
        'new Dog()'    | 'Pet[name=dog]'
        'new Animal()' | 'Pet[name=animal]'
    }

    def 'a sealed source with all branches leaves no value for a mapping of all equal names'() {
        def method = '@MapSubtype(source = Dog.class, target = Pet.class) ' +
                '@MapAll(source = "animal") Pet map(Animal animal); ' +
                '@Map(target = "name", constant = "dog") Pet dog(Dog dog);'
        def animal = 'public sealed interface Animal permits Dog { String getName(); }'
        def dog = 'public final class Dog implements Animal { public String getName() { return "d"; } }'
        def pet = 'public record Pet(String name) {}'

        expect:
        run([mapper(method), animal, dog, pet], 'new Dog()') == REFUSED
    }

    def 'the one parameter that is not ambient is the source'() {
        def human = 'public record Human(String name) {}'
        def method = '@MapAll Human map(Person person, @Ambient java.util.Locale locale);'

        expect:
        run([mapper(method), PERSON, human], 'new Person(), java.util.Locale.ROOT') == 'Human[name=ann]'
    }

    def 'a property that is new #where gives #expected'() {
        def person = "public class Person { public String getName() { return \"ann\"; } ${inSource} }"
        def second = "public class Extra { ${inSecond} }"
        def human = "public record Human(String name ${inTarget}) {}"
        def method = '@MapAll(source = "person") @MapAll(source = "extra") Human map(Person person, Extra extra);'
        def other = 'public String getNote() { return "n"; }'

        expect:
        run([mapper(method), person, second.replace('{  }', "{ ${other} }"), human], 'new Person(), new Extra()') ==
                expected

        where:
        where                  | inSource | inSecond | inTarget | expected
        'only in the target'   | ''       | ''       | ', String note, String email' | REFUSED
        'in both classes'      | 'public String getEmail() { return "e"; }' | '' | ', String note, String email' |
                'Human[name=ann, note=n, email=e]'
        'in the second source' | ''       | 'public String getNote() { return "n"; } public String getName() { return "x"; }' |
                ', String note' | REFUSED
    }

    private static String run(final List<String> declarations, final String arguments) {
        new MapperRunner({ List<JavaFileObject> sources ->
            PercolateCompiler.compileWith(['--release', '17'], sources as JavaFileObject[])
        }).run(declarations, 'map', arguments)
    }

    private static String mapper(final String method) {
        "@Mapper public interface TheMapper { ${method} }"
    }
}
