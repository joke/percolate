package io.github.joke.percolate.docs.merging

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors

/**
 * Backs the manual's page on merging a change into an object, and each text of an error on it and on the page on
 * {@code @MapAll}. The mappers are real source that the ordinary {@code compileTestJava} task compiles.
 */
@Tag('integration')
class MergingDocExampleSpec extends Specification {

    def 'a patch with equal names replaces the names, also with a null'() {
        def current = new Customer('c1', 3, 'ann', 'old')

        when:
        def customer = new CustomerMapperImpl().apply(current, new CustomerPatch('bea', lastName))

        then:
        0 * _

        expect:
        customer.id == 'c1'
        customer.version == 3L
        customer.firstName == 'bea'
        customer.lastName == lastName

        where:
        lastName << ['new', null]
    }

    def 'a property with a different name takes a @Map'() {
        def customer = new RenameMapperImpl().apply(new Customer('c1', 3, 'ann', 'old'), new RenamePatch('bea', 'new'))

        expect:
        customer.id == 'c1'
        customer.version == 3L
        customer.firstName == 'bea'
        customer.lastName == 'new'
    }

    def 'a complete nested object needs no over'() {
        def current = new Contact('c1', 'ann', new Address('main', 'rome'))

        def contact = new AddressMapperImpl().apply(current, new AddressPatch('side', 'oslo'))

        expect:
        contact.id == 'c1'
        contact.name == 'ann'
        contact.address.street == 'side'
        contact.address.city == 'oslo'
    }

    def 'a nested object with more properties keeps them'() {
        def current = new Branch('north', new Office('main', 'rome', 'it'))

        def branch = new OfficeMapperImpl().apply(current, new OfficePatch('side', 'milan'))

        expect:
        branch.name == 'north'
        branch.office.street == 'side'
        branch.office.city == 'milan'
        branch.office.country == 'it'
    }

    def 'a property of the patch goes into a nested object'() {
        def current = new Contact('c1', 'ann', new Address('main', 'rome'))

        def contact = new CityMapperImpl().apply(current, new CityPatch('bea', 'oslo'))

        expect:
        contact.id == 'c1'
        contact.name == 'bea'
        contact.address.street == 'main'
        contact.address.city == 'oslo'
    }

    def 'the current version stays'() {
        def document = new DocumentMapperImpl().apply(new Document('d1', 3, 'old'), new DocumentPatch(9, 'new'))

        expect:
        document.id == 'd1'
        document.version == 3L
        document.title == 'new'
    }

    def 'a method of the mapper keeps a value that the delta does not have: #sent'() {
        when:
        def profile = new ProfileMapperImpl().apply(new Profile('ann', 'nan'), new ProfileDelta(sent))

        then:
        0 * _

        expect:
        profile.login == 'ann'
        profile.nickname == expected

        where:
        sent  | expected
        'bea' | 'bea'
        null  | 'nan'
    }

    def 'the error for a different name without the @Map'() {
        def types = ['public record Customer(String id, long version, String firstName, @Nullable String lastName) {}',
                     'public record RenamePatch(String firstName, @Nullable String surname) {}']
        def mapper = '@Mapper public interface TheMapper { @MapAll(source = "patch", over = "current") ' +
                'Customer apply(Customer current, RenamePatch patch); }'

        expect:
        errors(compile([], [mapper] + types)) == ['apply(m.Customer,m.RenamePatch): nothing reads \'patch.surname\' ' +
                'of RenamePatch. Map it with @Map(target = "...", source = "patch.surname"), or leave it out with ' +
                '@Ignore(source = "patch.surname")']
    }

    def 'the error for a null that the target does not accept'() {
        def types = ['public record Customer(String id, String lastName) {}',
                     'public record CustomerPatch(@Nullable String lastName) {}']
        def mapper = '@Mapper public interface TheMapper { @MapAll(source = "patch", over = "current") ' +
                'Customer apply(Customer current, CustomerPatch patch); }'

        expect:
        errors(compile([], [mapper] + types)) == ['the source of the target \'lastName\' in ' +
                'apply(m.Customer,m.CustomerPatch) can be null, but the target is not @Nullable. Make the target ' +
                '@Nullable, declare a defaultValue in @Map, or add a method such as ' +
                '\'java.lang.String convert(@Nullable java.lang.String source)\'']
    }

    def 'the error for two sources of the page on @MapAll'() {
        def types = ['public record Customer(String id, String name) {}',
                     'public record Shipping(String id, String city) {}',
                     'public record Delivery(String id, String name, String city) {}']
        def mapper = '@Mapper public interface TheMapper { @MapAll(source = "customer") ' +
                '@MapAll(source = "shipping") Delivery map(Customer customer, Shipping shipping); }'

        expect:
        errors(compile([], [mapper] + types)) == ['map(m.Customer,m.Shipping): more than one @MapAll supplies ' +
                '\'id\' (customer.id, shipping.id). Add a @Map for each, such as @Map(target = "id", ' +
                'source = "customer.id"), or declare with \'over\' which object wins']
    }
}
