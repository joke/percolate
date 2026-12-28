package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject
import static io.github.joke.percolate.test.ErrorText.summary

/**
 * What is wrong with a {@code @MapAll}, and where the compiler says it. The annotations of the method under test start
 * on the line {@code METHOD_LINE}, one annotation on each line. javac has no position for an annotation that the
 * method has more than one time, so such an error stands at the method.
 */
@Tag('integration')
class MapAllErrorSpec extends Specification {

    private static final int METHOD_LINE = 7

    private static final String PERSON = 'public class Person { public String getName() { return ""; } ' +
            'public String getUserName() { return ""; } public int getAge() { return 0; } ' +
            'public Address getAddress() { return new Address(); } public Address getHome() { return new Address(); } ' +
            'public java.util.List<Address> getPast() { return java.util.List.of(); } }'
    private static final String ADDRESS = 'public class Address { public String getId() { return ""; } ' +
            'public String getCity() { return ""; } public String getVersion() { return ""; } }'
    private static final String CUSTOMER = 'public class Customer { public String getId() { return ""; } ' +
            'public String getVersion() { return ""; } public String getName() { return ""; } }'
    private static final String ORDER = 'public class Order { public String getId() { return ""; } ' +
            'public Customer getCustomer() { return new Customer(); } }'

    private static final String ALL = '@MapAll(source = "person")'

    def 'two sources with #name are one error: #problem'() {
        def errors = compile([type], annotations, "Human map(${parameters});")

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains(problem)
        // javac has no position for a repeated annotation, so the error stands at the method.
        errors.first().lineNumber == METHOD_LINE + annotations.size()

        where:
        name | type | annotations | parameters | problem
        'two parameters' | 'public record Human(String id) {}' |
                ['@MapAll(source = "customer")', '@MapAll(source = "address")'] | 'Customer customer, Address address' |
                'more than one @MapAll supplies \'id\' (customer.id, address.id). Add a @Map for each, such as ' +
                '@Map(target = "id", source = "customer.id")'
        'the opposite order' | 'public record Human(String id) {}' |
                ['@MapAll(source = "address")', '@MapAll(source = "customer")'] | 'Customer customer, Address address' |
                'more than one @MapAll supplies \'id\' (address.id, customer.id).'
        'two paths' | 'public record Human(String id) {}' |
                ['@MapAll(source = "order")', '@MapAll(source = "order.customer")'] | 'Order order' |
                'more than one @MapAll supplies \'id\' (order.id, order.customer.id).'
        'two properties' | 'public record Human(String id, String version) {}' |
                ['@MapAll(source = "customer")', '@MapAll(source = "address")'] | 'Customer customer, Address address' |
                '\'id\' (customer.id, address.id), \'version\' (customer.version, address.version)'
    }

    def 'two sources are no duplicate with #resolution'() {
        expect:
        compile([type], ['@MapAll(source = "customer")', '@MapAll(source = "address")', resolution],
                'Human map(Customer customer, Address address);').empty

        where:
        type | resolution
        'public record Human(String id, String name, String city) {}' | '@Map(target = "id", source = "customer.id")'
        'public class Human { public void setId(String id) {} public void setName(String name) {} ' +
                'public void setCity(String city) {} }' | '@Ignore(target = "id")'
    }

    def 'only one of two sources fits the type, and it is a duplicate'() {
        def errors = compile(['public record Human(int id) {}', 'public class Number { public int getId() { return 1; } }'],
                ['@MapAll(source = "customer")', '@MapAll(source = "number")'],
                'Human map(Customer customer, Number number);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('more than one @MapAll supplies \'id\'')
    }

    def 'a property that both sources have, and the target does not, is no duplicate'() {
        expect:
        compile(['public record Human(String city, String name) {}'],
                ['@MapAll(source = "customer")', '@MapAll(source = "address")'],
                'Human map(Customer customer, Address address);').empty
    }

    def 'a missing property proposes #proposal'() {
        def errors = compile([type], annotations, method)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('nothing sets ')
        texts(errors).first().contains(proposal)

        where:
        type | annotations | method | proposal
        'public record Human(String name, String username) {}' | [ALL] | 'Human map(Person person);' |
                'Did you mean \'person.userName\'?'
        'public record Human(String name, String nickname) {}' | [ALL] | 'Human map(Person person, String nickname);' |
                '@Map(target = "nickname", source = "nickname")'
        'public record Human(String name, String version) {}' | [ALL] | 'Human map(Person person);' |
                'nothing sets \'version\' of Human.'
    }

    def 'a mapping of all equal names with #name is one error'() {
        def errors = compile([type].flatten(), annotations, method)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains(problem)
        errors.first().lineNumber == METHOD_LINE + line

        where:
        name | type | annotations | method | line | problem
        'no equal name' | 'public record Human(String title) {}' | [ALL] | 'Human map(Person person);' | 0 |
                '@MapAll from \'person\' has no effect'
        'each property declared' | 'public record Human(String name) {}' |
                [ALL, '@Map(target = "name", source = "person.name")'] | 'Human map(Person person);' | 0 |
                '@MapAll from \'person\' has no effect: Human has no property without a declaration'
        'each property ignored'| 'public class Human { public void setName(String name) {} }' |
                [ALL, '@Ignore(target = "name")'] | 'Human map(Person person);' | 0 |
                '@MapAll from \'person\' has no effect'
        'no effect and a wrong name' | 'public record Human(String name) {}' |
                [ALL, '@Map(target = "nmae", source = "person.name")'] | 'Human map(Person person);' | 1 |
                'the target \'nmae\' does not exist'
        'the same declaration two times' | 'public record Human(String name) {}' | ['@MapAll', ALL] |
                'Human map(Person person);' | 2 | '@MapAll from \'person\' is declared two times'
        'a target that has a source' | 'public record Human(Address address) {}' |
                ['@Map(target = "address", source = "person.address")',
                 '@MapAll(target = "address", source = "person.home")'] | 'Human map(Person person);' | 1 |
                'the target \'address\' has a @Map and a @MapAll. Remove one of them'
        'a return value that has a source' | 'public record Human(String name) {}' |
                [ALL, '@Map(source = "person")'] | 'Human map(Person person);' | 0 |
                'the return value has a @Map and a @MapAll. Remove one of them'
        'two parameters without a source' | 'public record Human(String id) {}' | ['@MapAll'] |
                'Human map(Customer customer, Address address);' | 0 |
                '@MapAll needs a source, because the method has more than one parameter: customer, address'
        'no parameter that can be the source' | 'public record Human(String id) {}' | ['@MapAll'] |
                'Human map(@Ambient Customer customer);' | 0 |
                '@MapAll needs a source, because the method has no parameter without @Ambient'
        'a path that does not exist' | 'public record Human(String id) {}' |
                ['@MapAll(source = "person.adress")'] | 'Human map(Person person);' | 0 |
                'Did you mean \'person.address\'?'
        'a path to a list' | 'public record Human(String id) {}' | ['@MapAll(source = "person.past")'] |
                'Human map(Person person);' | 0 | 'Declare @MapAll on a method that converts one element'
        'a list as the target' | 'public record Human(String id) {}' | ['@MapAll'] |
                'List<Human> map(List<Person> people);' | 0 | 'Declare @MapAll on a method that creates one element'
        'an interface as the target' | 'public interface Human {}' | [ALL] | 'Human map(Person person);' | 0 |
                'it is an interface without a builder. Add a method of your own that creates it, and remove the @MapAll'
        'an enum as the target' | 'public enum Human { A }' | [ALL] | 'Human map(Person person);' | 0 |
                'Add a method of your own that creates it, and remove the @MapAll'
        'a wrong name for a nested target' | 'public record Human(Address address) {}' |
                [ALL, '@MapAll(target = "adress", source = "person.home")'] | 'Human map(Person person);' | 2 |
                'the target \'adress\' does not exist'
        'a part of a property' |
                ['public record Human(String name, Place address) {}', 'public record Place(String id, String city) {}'] |
                [ALL, '@Map(target = "address.city", source = "person.name")'] |
                'Human map(Person person);' | 1 | 'nothing sets \'address.id\' of Place'
    }

    def 'a wrong declaration that is written two times is one error: #problem'() {
        def errors = compile(['public record Human(String name) {}'], [declaration, declaration], method)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains(problem)

        where:
        declaration                        | method                                  | problem
        '@MapAll(source = "persn")'        | 'Human map(Person person);'             | 'the source \'persn\' does not exist'
        '@MapAll'                          | 'Human map(Person a, Person b);'        | '@MapAll needs a source'
        '@MapAll(source = "person.past")'  | 'Human map(Person person);'             | 'converts one element'
    }

    def 'a repeated mapping without an equal name is one error'() {
        def errors = compile(['public class Human {}'], ['@MapAll', ALL], 'Human map(Person person);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('is declared two times')
    }

    def 'a wrong declaration below #name is not also a mapping without an effect'() {
        def errors = compile(['public record Human(Place address) {}', 'public record Place(String city) {}'],
                annotations, 'Human map(Person person);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains(problem)

        where:
        name | annotations | problem
        'a nested target, from a @Map' | [ALL, '@Map(target = "address.cty", source = "person.name")'] |
                'the target \'address.cty\' does not exist'
        'a nested target, from a @MapAll' | [ALL, '@MapAll(target = "address.cty", source = "person.home")'] |
                'the target \'address.cty\' does not exist'
        'a property that takes a @MapAll' | [ALL, '@MapAll(target = "address.city", source = "person.home")'] |
                'String has no property without a declaration'
    }

    def 'an ignored property that cannot be left out is one error'() {
        def errors = compile(['public record Human(String name) {}'], [ALL, '@Ignore(target = "name")'],
                'Human map(Person person);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('@Ignore names \'name\'')
    }

    def 'a getter that the generated class cannot call is named: #name'() {
        def types = ['public class Secret { private String getName() { return ""; } ' + rest + ' }', human]
        def errors = compile(types, annotations, "Human map(${parameters});")

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains("cannot read 'secret.name': getName() of m.Secret is not accessible")
        !texts(errors).first().contains('has no property with the name')

        where:
        name | rest | human | annotations | parameters
        'the only property' | '' | 'public record Human(String name) {}' | ['@MapAll'] | 'Secret secret'
        'one of two properties' | 'public int getAge() { return 1; }' |
                'public record Human(String name, int age) {}' | ['@MapAll'] | 'Secret secret'
        'a second source supplies it' | '' | 'public record Human(String name) {}' |
                ['@MapAll(source = "secret")', '@MapAll(source = "person")'] | 'Secret secret, Person person'
    }

    def 'each sentence of the proposals is separate, and stands one time'() {
        def errors = compile(['public record Human(String username, String uSerName) {}'], [ALL],
                'Human map(Person person);')

        expect:
        texts(errors).size() == 1
        !texts(errors).first().contains('?.')
        texts(errors).first().count('Did you mean \'person.userName\'?') == 1
    }

    def 'a sealed source with all branches is refused because no value reaches the @MapAll'() {
        def errors = compile(['public sealed interface Animal permits Dog { String getName(); }',
                              'public final class Dog implements Animal { public String getName() { return ""; } }',
                              'public record Pet(String name) {}'],
                ['@MapSubtype(source = Dog.class, target = Pet.class)', ALL.replace('person', 'animal')],
                'Pet map(Animal animal); @Map(target = "name", constant = "d") Pet dog(Dog dog);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('no value reaches the declared parts of the target')
    }

    def 'a nested object with a type of equal property names still needs a conversion'() {
        def errors = compile(['public record Human(Place address) {}',
                              'public record Place(String id, String city, String version) {}'],
                [ALL], 'Human map(Person person);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('no conversion from m.Address to m.Place')
    }

    def 'a @MapAll on a part that is no property is an error: #target'() {
        def errors = compile(['public record Human(String name) {}'],
                [ALL, "@MapAll(target = \"${target}\", source = \"person\")"], 'Human map(Person person);')

        expect:
        texts(errors).any { it.contains("the target '${target}' is not a property") }

        where:
        target << ['<argument>', 'name.<argument>']
    }

    def 'a mapping of all equal names on a method with a body is one error'() {
        def errors = compile(['public record Human(String name) {}'], [ALL],
                'default Human map(Person person) { return new Human(""); }')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('the method has a body, so its mapping annotations have no effect')
    }

    def 'two supertypes of which only one has a mapping of all equal names are an error'() {
        def errors = compile(['public record Human(String name) {}',
                              'interface Left { @io.github.joke.percolate.MapAll Human make(Person person); }',
                              'interface Right { Human make(Person person); }',
                              '@io.github.joke.percolate.Mapper interface Child extends Left, Right {}'],
                [], '')

        expect:
        texts(errors).any { it.contains('with different mapping declarations') }
    }

    def 'two supertypes that differ only in over are an error'() {
        def errors = compile(['public record Human(String name) {}',
                              'interface Left { @io.github.joke.percolate.MapAll(source = "patch", over = "current") ' +
                                      'Human make(Person current, Person patch); }',
                              'interface Right { @io.github.joke.percolate.MapAll(source = "patch") ' +
                                      'Human make(Person current, Person patch); }',
                              '@io.github.joke.percolate.Mapper interface Child extends Left, Right {}'],
                [], '')

        expect:
        texts(errors).any { it.contains('with different mapping declarations') }
    }

    def 'an empty over is an error'() {
        def errors = compile(['public record Human(String name) {}'], ['@MapAll(source = "person", over = "")'],
                'Human map(Person person);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('@MapAll has an empty over')
    }

    private static final String OVER = '@MapAll(source = "patch", over = "current")'
    private static final String PATCHED = 'Human map(Current current, Patch patch);'
    private static final String NO_EFFECT = 'the over \'current\' of @MapAll from \'patch\' has no effect: '

    def 'a null of the patch that the target does not accept fails as with a @Map'() {
        def types = patchTypes('String id, String name', '@org.jspecify.annotations.Nullable String name',
                '@org.jspecify.annotations.NonNull String id, @org.jspecify.annotations.NonNull String name')

        when:
        def layered = texts(compile(types, [OVER], PATCHED))
        def declared = texts(compile(types, ['@Map(target = "id", source = "current.id")',
                                             '@Map(target = "name", source = "patch.name")'], PATCHED))

        then:
        0 * _

        expect:
        layered.size() == 1
        layered.first().contains('the source of the target \'name\'')
        layered == declared
    }

    def 'a patch with #name fails'() {
        def errors = compile(patchTypes(current, patch, human), [OVER], PATCHED)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains(problem)

        where:
        name | current | patch | human | problem
        'a type without a conversion' | 'String id, java.util.Locale born' | 'Thread born' |
                'String id, java.util.Locale born' | 'no conversion from java.lang.Thread to java.util.Locale'
        'a property that neither object has' | 'String id' | 'String name' |
                'String id, String name, String country' | 'nothing sets \'country\' of Human'
    }

    def 'an over with #name is an error'() {
        def errors = compile(patchTypes('String id', 'String name', 'String id, String name') +
                ['public record Holder(java.util.List<Current> all) {}'],
                ["@MapAll(source = \"patch\", over = \"${over}\")"], "Human map(${parameters});")

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains(problem)
        errors.first().lineNumber == METHOD_LINE

        where:
        name | over | parameters | problem
        'a wrong name' | 'curent' | 'Current current, Patch patch' | 'Did you mean \'current\'?'
        'a sequence' | 'holder.all' | 'Holder holder, Patch patch' | 'and @MapAll reads the properties of one object'
    }

    def 'a property of the patch that #name is not replaced by the current one'() {
        def patch = "public class Patch { ${member} public String getFirstName() { return \"\"; } }"
        def types = ['public record Current(String id, String firstName, String lastName) {}', patch.toString(),
                     'public record Human(String id, String firstName, String lastName) {}']

        expect:
        def errors = texts(compile(types, [OVER], PATCHED))
        errors.size() == 1
        errors.first().contains('@MapAll cannot read \'patch.lastName\': ')
        compile(types, [OVER, '@Map(target = "lastName", source = "current.lastName")'], PATCHED).empty

        where:
        name | member
        'is a private field without an accessor' | 'private String lastName;'
        'has a private accessor' | 'private String getLastName() { return ""; }'
    }

    def 'a package-private accessor of a patch in a different package is not replaced'() {
        def sources = [
                PercolateCompiler.source('m.Current', 'package m;',
                        'public record Current(String firstName, String lastName) {}'),
                PercolateCompiler.source('other.Patch', 'package other;',
                        'public class Patch { String getLastName() { return ""; } ' +
                                'public String getFirstName() { return ""; } }'),
                PercolateCompiler.source('m.Human', 'package m;',
                        'public record Human(String firstName, String lastName) {}'),
                PercolateCompiler.source('m.M', 'package m;', 'import io.github.joke.percolate.*;',
                        '@Mapper public interface M {', OVER, 'Human map(Current current, other.Patch patch);', '}')]

        when:
        def errors = texts(PercolateCompiler.compileWith(['--release', '17'], sources as JavaFileObject[]).errors())

        then:
        0 * _

        expect:
        errors.size() == 1
        errors.first().contains('@MapAll cannot read \'patch.lastName\': getLastName() of other.Patch is not accessible')
    }

    def 'an over has no effect, because #name'() {
        def errors = compile(patchTypes(current, patch, human), annotations, PATCHED)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains(problem)

        where:
        name | current | patch | human | annotations | problem
        'the patch supplies all' | 'String id' | 'String id' | 'String id' | [OVER] |
                NO_EFFECT + '\'patch\' or a different declaration supplies all that \'current\' has for Human. Remove it'
        'no name is equal' | 'String title' | 'String id' | 'String id' | [OVER] |
                NO_EFFECT + '\'current\' has no property with the name of an open property of Human. Remove it'
        'a @Map supplies the only one' | 'String id' | 'String name' | 'String id, String name' |
                [OVER, '@Map(target = "id", source = "current.id")'] |
                NO_EFFECT + '\'current\' has no property with the name of an open property of Human. Remove it'
        'both paths are equal' | 'String id' | 'String id' | 'String id' |
                ['@MapAll(source = "patch", over = "patch")'] |
                'the over \'patch\' of @MapAll from \'patch\' has no effect: \'patch\' or a different declaration'
        'the patch supplies nothing' | 'String id' | 'String title' | 'String id' | [OVER] |
                '@MapAll from \'patch\' has no effect: \'patch\' has no property with the name of an open property'
        'there is no open property' | 'String id' | 'String id' | 'String id' |
                [OVER, '@Map(target = "id", source = "current.id")'] |
                '@MapAll from \'patch\' has no effect: Human has no property without a declaration'
    }

    def 'a wrong declaration is not also an over without an effect'() {
        def errors = compile(patchTypes('String id', 'String id', 'String id'),
                [OVER, '@Map(target = "nmae", constant = "n")'], PATCHED)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('the target \'nmae\' does not exist')
    }

    def 'an over without an effect is a part of the error for a missing supply'() {
        def errors = compile(patchTypes('String title', 'String id', 'String id, String name'), [OVER], PATCHED)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('nothing sets \'name\' of Human')
        texts(errors).first().contains(NO_EFFECT)
    }

    def 'an over that cannot be read says so'() {
        def types = ['public class Current { private String getId() { return ""; } }',
                     'public record Patch(String name) {}',
                     'public class Human { public void setId(String id) {} public void setName(String name) {} }']
        def errors = compile(types, [OVER], PATCHED)

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('nothing sets \'id\' of Human')
        texts(errors).first().contains(NO_EFFECT + 'it cannot read \'current.id\': ')
    }

    def 'two sources without an over are told about it'() {
        def errors = compile(patchTypes('String name', 'String name', 'String name'),
                ['@MapAll(source = "current")', '@MapAll(source = "patch")'], PATCHED)

        expect:
        texts(errors).size() == 1
        texts(errors).first().endsWith('more than one @MapAll supplies \'name\' (current.name, patch.name). Add a @Map ' +
                'for each, such as @Map(target = "name", source = "current.name"), or declare with \'over\' which ' +
                'object wins')
    }

    def 'a third source beside an over is a duplicate, also with a @Map'() {
        def types = patchTypes('String name, String status', 'String name', 'String name, String status') +
                ['public record Defaults(String status, String extra) {}']
        def parameters = 'Human map(Current current, Patch patch, Defaults defaults);'
        def all = [OVER, '@MapAll(source = "defaults")']

        when:
        def errors = texts(compile(types, all, parameters))

        then:
        0 * _

        expect:
        errors.size() == 1
        errors.first().endsWith('more than one @MapAll supplies \'status\' (current.status, defaults.status). Add a ' +
                '@Map for each, such as @Map(target = "status", source = "current.status")')
    }

    def 'two mappings with the same over name its path one time'() {
        def types = patchTypes('String status', 'String name', 'String name, String status, String city') +
                ['public record Other(String city) {}']
        def errors = compile(types, [OVER, '@MapAll(source = "other", over = "current")'],
                'Human map(Current current, Patch patch, Other other);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('more than one @MapAll supplies \'status\' (current.status). Add a @Map')
        !texts(errors).first().contains('which object wins')
    }

    def 'an over on a method whose branches cover each value has no effect to apply to'() {
        def types = ['public record Current(String id) {}',
                     'public sealed interface Patch permits Change { String name(); }',
                     'public record Change(String name) implements Patch {}',
                     'public record Human(String id, String name) {}']
        def method = 'Human map(@Ambient Current current, Patch patch); ' +
                'default Human change(Change change) { return new Human("", change.name()); }'
        def branch = '@MapSubtype(source = Change.class, target = Human.class)'

        expect:
        texts(compile(types, [branch, OVER], method)) == ['map(m.Current,m.Patch): no value reaches the declared parts ' +
                'of the target, because the branches cover each value of the source. Remove it']
    }

    def 'a missing conversion stands at the mapping of all equal names, and names source and target'() {
        def errors = compile(['public record Human(Customer address, String name) {}'],
                [ALL, '@Deprecated'], 'Human map(Person person);')

        expect:
        texts(errors).size() == 1
        texts(errors).first().contains('for the target \'address\' (source \'person.address\')')
        errors.first().lineNumber == METHOD_LINE
    }

    private static List<String> patchTypes(final String current, final String patch, final String human) {
        ["public record Current(${current}) {}".toString(), "public record Patch(${patch}) {}".toString(),
         "public record Human(${human}) {}".toString()]
    }

    private static List compile(final List<String> types, final List<String> annotations, final String method) {
        def sources = ([PERSON, ADDRESS, CUSTOMER, ORDER] + types).collect { String body ->
            def name = (body =~ /(?:class|interface|record|enum)\s+(\w+)/)[0][1]
            PercolateCompiler.source("m.${name}", 'package m;', body)
        }
        def lines = ['package m;', 'import io.github.joke.percolate.*;', 'import io.github.joke.percolate.Map;',
                     'import java.util.*;', '@Mapper public interface M {', ''] + annotations + [method, '}']
        sources << PercolateCompiler.source('m.M', lines as String[])
        PercolateCompiler.compileWith(['--release', '17'], sources as JavaFileObject[]).errors()
    }

    private static List<String> texts(final List errors) {
        errors.collect { summary(it.getMessage(Locale.ROOT)) }
    }
}
