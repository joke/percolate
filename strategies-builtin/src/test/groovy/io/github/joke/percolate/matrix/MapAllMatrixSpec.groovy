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

    private static final String OVER = '@MapAll(source = "patch", over = "current") '
    private static final String APPLY = 'Customer map(Customer current, CustomerPatch patch);'
    private static final String REVERSED = 'Customer map(CustomerPatch patch, Customer current);'

    private static final String CUSTOMER = 'public record Customer(String id, Long version, String firstName, ' +
            '@Nullable String lastName) {}'
    private static final String PATCH = 'public record CustomerPatch(String firstName, @Nullable String lastName) {}'
    private static final String CURRENT = 'new Customer("c1", 3L, "old", "name")'

    def 'a patch over the current object gives #form the same values as with #declarations'() {
        def current = 'public class Current { public String getName() { return "old"; } ' +
                'public int getAge() { return 7; } }'
        def patch = 'public class Patch { public String getName() { return "new"; } }'
        def method = declarations + 'Human map(Current current, Patch patch);'

        expect:
        run([mapper(method), current, patch, FORMS[form]], 'new Current(), new Patch()') == 'new 7'

        where:
        [form, row] << [FORMS.keySet(), [
                ['a patch', OVER],
                ['a declaration for each property',
                 '@Map(target = "name", source = "patch.name") @Map(target = "age", source = "current.age") '],
        ]].combinations()
        declarations = row[1]
    }

    def 'a patch over the current object with #values gives #expected: #declarations'() {
        expect:
        run([mapper(declarations + method), CUSTOMER, PATCH], arguments) == expected

        where:
        values          | declarations | method   | patched                       | expected
        'two new names' | OVER         | APPLY    | 'new CustomerPatch("new", "n")' | 'Customer[id=c1, version=3, firstName=new, lastName=n]'
        'two new names' | OVER         | REVERSED | 'new CustomerPatch("new", "n")' | 'Customer[id=c1, version=3, firstName=new, lastName=n]'
        'a null'        | OVER         | APPLY    | 'new CustomerPatch("new", null)' | 'Customer[id=c1, version=3, firstName=new, lastName=null]'
        'a null'        | '@Map(target = "id", source = "current.id") @Map(target = "version", source = "current.version") ' +
                '@Map(target = "firstName", source = "patch.firstName") ' +
                '@Map(target = "lastName", source = "patch.lastName") ' | APPLY | 'new CustomerPatch("new", null)' |
                'Customer[id=c1, version=3, firstName=new, lastName=null]'
        arguments = method == REVERSED ? "${patched}, ${CURRENT}" : "${CURRENT}, ${patched}"
    }

    def 'a patch supplies a property that the current object does not have'() {
        def current = 'public record Current(String id) {}'
        def patch = 'public record Patch(String email) {}'
        def human = 'public record Human(String id, String email) {}'
        def method = '@MapAll(source = "patch", over = "current") Human map(Current current, Patch patch);'

        expect:
        run([mapper(method), current, patch, human], 'new Current("c"), new Patch("e")') == 'Human[id=c, email=e]'
    }

    def 'a patch over an ambient object, without a source'() {
        def method = '@MapAll(over = "current") Customer map(@Ambient Customer current, CustomerPatch patch);'

        expect:
        run([mapper(method), CUSTOMER, PATCH], "${CURRENT}, new CustomerPatch(\"new\", \"n\")") ==
                'Customer[id=c1, version=3, firstName=new, lastName=n]'
    }

    def 'a patch over a nested object, from #source'() {
        def types = [
                'public record Address(String city, String country) {}',
                'public record Customer(String name, Address address) {}',
                'public record AddressPatch(String city) {}',
                'public record CustomerPatch(AddressPatch address) {}',
        ]
        def method = '@MapAll(source = "current") ' +
                "@MapAll(target = \"address\", source = \"${source}\", over = \"current.address\") " +
                "Customer map(Customer current, ${parameter} patch);"

        expect:
        run([mapper(method)] + types, "new Customer(\"c\", new Address(\"old\", \"it\")), ${argument}") ==
                'Customer[name=c, address=Address[city=rome, country=it]]'

        where:
        source          | parameter       | argument
        'patch'         | 'AddressPatch'  | 'new AddressPatch("rome")'
        'patch.address' | 'CustomerPatch' | 'new CustomerPatch(new AddressPatch("rome"))'
    }

    def 'a list of the patch replaces the complete list'() {
        def types = [
                'public record Current(String id, java.util.List<String> tags) {}',
                'public record Patch(java.util.List<String> tags) {}',
                'public @interface Unmodifiable {}',
                'public record Human(String id, @Unmodifiable java.util.List<String> tags) { ' +
                        'public String toString() { try { tags.add("x"); return "modifiable"; } ' +
                        'catch (UnsupportedOperationException e) { return id + " " + tags; } } }',
        ]
        def method = '@MapAll(source = "patch", over = "current") Human map(Current current, Patch patch);'

        expect:
        run([mapper(method)] + types,
                'new Current("c", java.util.List.of("a")), new Patch(new java.util.ArrayList<>(java.util.List.of("b")))') ==
                'c [b]'
    }

    def 'a different name in the patch with #declaration gives #expected'() {
        def patch = 'public record CustomerPatch(String firstName, String surname) {}'
        def method = OVER + declaration + APPLY

        expect:
        run([mapper(method), CUSTOMER, patch], "${CURRENT}, new CustomerPatch(\"new\", \"sur\")") == expected

        where:
        declaration                                         | expected
        '@Map(target = "lastName", source = "patch.surname") ' |
                'Customer[id=c1, version=3, firstName=new, lastName=sur]'
        ''                                                  | REFUSED
        '@Ignore(source = "patch.surname") '                | 'Customer[id=c1, version=3, firstName=new, lastName=name]'
    }

    def 'one flat patch feeds the object and its nested object, with #level'() {
        def types = [
                'public record Address(String city, String country) {}',
                'public record Customer(String id, String name, Address address) {}',
                'public record CustomerPatch(String name, String city) {}',
        ]
        def method = OVER + '@MapAll(target = "address", source = "patch", over = "current.address") ' + level + APPLY

        expect:
        run([mapper(method)] + types,
                'new Customer("i", "old", new Address("main", "it")), new CustomerPatch("new", "rome")') ==
                'Customer[id=i, name=new, address=Address[city=rome, country=it]]'

        where:
        level << ['', '@Unmapped(source = Unmapped.Level.ERROR) ']
    }

    def 'a patch applies to a value without a branch: #argument'() {
        def types = [
                'public record Current(String id) {}',
                'public class Patch { public String getName() { return "new"; } }',
                'public class SpecialPatch extends Patch {}',
                'public class Human { private final String text; public Human(String id, String name) ' +
                        '{ text = id + " " + name; } public String toString() { return text; } }',
                'public class Special extends Human { public Special() { super("s", "special"); } }',
        ]
        def method = '@MapSubtype(source = SpecialPatch.class, target = Special.class) ' +
                '@MapAll(source = "patch", over = "current") Human map(@Ambient Current current, Patch patch); ' +
                'default Special special(SpecialPatch patch) { return new Special(); }'

        expect:
        run([mapper(method)] + types, "new Current(\"c\"), new ${argument}()") == expected

        where:
        argument       | expected
        'Patch'        | 'c new'
        'SpecialPatch' | 's special'
    }

    def 'the current version stays with a @Map and an @Ignore'() {
        def patch = 'public record CustomerPatch(String firstName, Long version) {}'
        def method = OVER + '@Map(target = "version", source = "current.version") @Ignore(source = "patch.version") ' +
                APPLY

        expect:
        run([mapper(method), CUSTOMER, patch], "${CURRENT}, new CustomerPatch(\"new\", 9L)") ==
                'Customer[id=c1, version=3, firstName=new, lastName=name]'
    }

    def 'a part of a nested object comes from the patch'() {
        def types = [
                'public record Address(String street, String city) {}',
                'public record Customer(String id, String name, Address address) {}',
                'public record CustomerPatch(String name, String city) {}',
        ]
        def method = OVER + '@MapAll(target = "address", source = "current.address") ' +
                '@Map(target = "address.city", source = "patch.city") ' + APPLY

        expect:
        run([mapper(method)] + types,
                'new Customer("i", "c", new Address("main", "old")), new CustomerPatch("new", "rome")') ==
                'Customer[id=i, name=new, address=Address[street=main, city=rome]]'
    }

    def 'an ignored property keeps its default, and not the value of the current object'() {
        def current = 'public class Current { public String getName() { return "old"; } ' +
                'public String getId() { return "i"; } public Long getVersion() { return 3L; } }'
        def patch = 'public class Patch { public String getName() { return "new"; } }'
        def human = 'public class Human { String id; String name; Long version = 0L; ' +
                'public void setId(String id) { this.id = id; } ' +
                'public void setName(String name) { this.name = name; } ' +
                'public void setVersion(Long version) { this.version = version; } ' +
                'public String toString() { return id + " " + name + " " + version; } }'
        def method = OVER + '@Ignore(target = "version") Human map(Current current, Patch patch);'

        expect:
        run([mapper(method), current, patch, human], 'new Current(), new Patch()') == 'i new 0'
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
