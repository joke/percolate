package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors

/** What is wrong with a {@code @Reverse}, and what the compiler says then. */
@Tag('integration')
class ReverseErrorSpec extends Specification {

    private static final List<String> TYPES = [
            'public record Person(String name) {}',
            'public record Dto(String title) {}',
            'public record Other(String name) {}',
    ]

    private static final String TO = '@Map(target = "title", source = "p.name") Dto toDto(Person p); '
    private static final String BACK = '@Reverse Person map(Dto dto);'

    def 'the first method cannot be selected: #name'() {
        def found = messages([mapper(methods)] + TYPES)

        expect:
        found.size() == 1
        found.first().contains(text)

        where:
        name | methods | text
        'no candidate' | BACK | 'that takes m.Person and returns m.Dto'
        'several candidates' | TO + '@Map(target = "title", source = "p.name") Dto toSummary(Person p); ' + BACK |
                "'toDto(m.Person)' and 'toSummary(m.Person)'. Name one, such as @Reverse(\"toDto\")"
        'an unknown name' | TO + '@Reverse("nothing") Person map(Dto dto);' | "no abstract method 'nothing'"
        'a method with a body' | TO + 'default Dto other(Person p) { return new Dto(p.name()); } @Reverse("other") Person map(Dto dto);' |
                "'other' has a body"
        'different types' | TO + '@MapAll(source = "p") Other other(Person p); @Reverse("other") Person map(Dto dto);' |
                "'other(m.Person)' does not take m.Person and return m.Dto"
        'two sources' | TO + '@Map(target = "title", source = "p.name") @Ignore(source = "q") Dto other(Person p, Person q); @Reverse("other") Person map(Dto dto);' |
                'does not have exactly one parameter that is not @Ambient'
        'two overloads' | TO + '@Map(target = "title", source = "p.name") Dto toDto(Person p, @Ambient String a); @Reverse("toDto") Person map(Dto dto);' |
                "more than one method 'toDto'"
        'two parameters at the reverse' | TO + '@Reverse Person map(Dto dto, Dto other);' |
                'needs exactly one parameter that is not @Ambient'
        'a second reverse declaration' | TO + '@io.github.joke.percolate.thirdparty.Mirror ' + BACK | 'two times'
    }

    def 'a named method that is a reverse is no candidate'() {
        def found = messages([mapper(TO + BACK + ' @Reverse("map") Dto again(Person p);')] + TYPES)

        expect:
        found.any { it.contains("'map(m.Dto)' is a reverse itself") }
    }

    def 'a method of a used type is no candidate'() {
        def found = messages([
                '@Mapper(uses = Used.class) public interface TheMapper { ' + BACK + ' }',
                'public class Used { public Dto toDto(Person p) { return new Dto(p.name()); } }'] + TYPES)

        expect:
        found.size() == 1
        found.first().contains('no method can be the first one')
    }

    def 'a method with a body cannot be a reverse'() {
        def found = messages([mapper(TO + '@Reverse default Person map(Dto dto) { return new Person(""); }')] + TYPES)

        expect:
        found.size() == 1
        found.first().contains('the method has a body')
    }

    def 'two supertypes that differ only in the reverse declaration are a conflict'() {
        def found = messages([
                '@Mapper public interface TheMapper extends Left, Right { Dto toDto(Person p); }',
                'public interface Left { @Reverse Person map(Dto dto); }',
                'public interface Right { Person map(Dto dto); }'] + TYPES)

        expect:
        found.any { it.contains('with different mapping declarations') }
    }

    def 'a declaration cannot be reversed: #name'() {
        def found = messages([mapper(methods)] + types)

        expect:
        found.size() == 1
        found.first().contains(text)

        where:
        name | methods | types | text
        'a named method' |
                '@Map(target = "name", source = "p.name", using = "trim") Dto to(Person p); default String trim(String s) { return s.trim(); } ' + BACK |
                ['public record Person(String name) {}', 'public record Dto(String name) {}'] |
                "the line for 'name' from 'p.name' of 'to(m.Person)' has using, and a method cannot be reversed. Add an own @Map for 'name'"
        'one source that feeds two targets' |
                '@Map(target = "title", source = "p.name") @Map(target = "label", source = "p.name") Dto to(Person p); ' + BACK |
                ['public record Person(String name) {}', 'public record Dto(String title, String label) {}'] |
                "the lines for 'title' and 'label' of 'to(m.Person)' both set 'name'"
        'an option with a reason' |
                '@io.github.joke.percolate.thirdparty.Link(target = "day", source = "p.born", format = "yy", refusal = "a century is lost") Dto to(Person p); ' + BACK |
                ['public record Person(java.time.LocalDate born) {}', 'public record Dto(String day) {}'] | 'a century is lost'
        'an option without a statement' |
                '@io.github.joke.percolate.thirdparty.Link(target = "day", source = "p.born", format = "yyyy-MM-dd") Dto to(Person p); ' + BACK |
                ['public record Person(java.time.LocalDate born) {}', 'public record Dto(String day) {}'] |
                "the option 'format' of 'to(m.Person)' has no reverse. Add an own declaration for 'born'"
        'branches' |
                '@MapSubtype(source = Dog.class, target = DogDto.class) PetDto to(Pet pet); @MapAll(source = "dog") DogDto dog(Dog dog); @Reverse("to") Pet map(PetDto dto);' |
                ['public sealed interface Pet permits Dog {}', 'public record Dog(String name) implements Pet {}',
                        'public interface PetDto {}', 'public record DogDto(String name) implements PetDto {}'] |
                "a branch of 'to(m.Pet)' has no reverse: @MapSubtype cannot be reversed"
        'two enum entries with one target' |
                '@MapEnum(source = "A", target = "OTHER") @MapEnum(source = "B", target = "OTHER") Colour to(Shade s); @Reverse Shade map(Colour c);' |
                ['public enum Shade { A, B }', 'public enum Colour { OTHER }'] |
                "give 'OTHER'"
        'an enum entry and an equal name' |
                '@MapEnum(source = "B", target = "A") Colour to(Shade s); @Reverse Shade map(Colour c);' |
                ['public enum Shade { A, B }', 'public enum Colour { A }'] |
                'A also goes to A by its name'
    }

    def 'an error of a derived declaration stands at the declaration of the reverse'() {
        def compilation = compile([], [
                mapper('@Map(target = "name", source = "p.name", using = "trim") Dto to(Person p); ' +
                        'default String trim(String s) { return s.trim(); } ' + BACK),
                'public record Person(String name) {}',
                'public record Dto(String name) {}'])
        def error = compilation.errors().first()

        expect:
        error.source.getCharContent(false).toString().substring(error.position as int).startsWith('@Reverse')
    }

    def 'two branches give one error, also with an own branch at the reverse: #own'() {
        def found = messages([
                mapper('@MapSubtype(source = Dog.class, target = DogDto.class) ' +
                        '@MapSubtype(source = Cat.class, target = CatDto.class) PetDto to(Pet pet); ' +
                        '@MapAll(source = "dog") DogDto dog(Dog dog); @MapAll(source = "cat") CatDto cat(Cat cat); ' +
                        "@MapAll(source = \"dto\") Dog dogBack(DogDto dto); ${own} @Reverse(\"to\") Pet map(PetDto dto);"),
                'public sealed interface Pet permits Dog, Cat {}',
                'public record Dog(String name) implements Pet {}',
                'public record Cat(String name) implements Pet {}',
                'public sealed interface PetDto permits DogDto, CatDto {}',
                'public record DogDto(String name) implements PetDto {}',
                'public record CatDto(String name) implements PetDto {}'])

        expect:
        found.size() == 1
        found.first().contains("a branch of 'to(m.Pet)' has no reverse: @MapSubtype cannot be reversed")

        where:
        own << ['', '@MapSubtype(source = DogDto.class, target = Dog.class)']
    }

    def 'a mapping over a second object cannot be reversed, declared with #declaration'() {
        def found = messages([
                mapper("${declaration} Person to(Patch patch); @Reverse Patch map(Person person);"),
                'public record Person(String id, String name) {}',
                'public record Patch(String name, Person current) {}'])

        expect:
        found.any { it.contains("'to(m.Patch)' takes equal names from two objects, which cannot be reversed") }
        found.every { !it.contains('@MapAll') }

        where:
        declaration << [
                '@MapAll(source = "patch", over = "patch.current")',
                '@io.github.joke.percolate.thirdparty.Overlay(patch = "patch", base = "patch.current")']
    }

    def 'a name that the first method gave a different value is not copied'() {
        def found = messages([
                mapper('@MapAll(source = "p") @Map(target = "name", source = "p.nickname") Dto to(Person p); @Reverse Person map(Dto dto);'),
                'public record Person(String name, String nickname) {}',
                'public record Dto(String name, String nickname) {}'])

        expect:
        found.size() == 1
        found.first().contains("nothing sets 'name' of Person")
    }

    def 'an ignored source is not reversed'() {
        def found = messages([
                mapper('@Map(target = "name", source = "p.name") @Ignore(source = "p.password") Dto to(Person p); @Reverse Person map(Dto dto);'),
                'public record Person(String name, String password) {}',
                'public record Dto(String name) {}'])

        expect:
        found.size() == 1
        found.first().contains("nothing sets 'password'")
    }

    def 'an ignored target is not reported as unread'() {
        expect:
        messages([
                mapper('@Map(target = "name", source = "p.name") @Ignore(target = "version") Dto to(Person p); ' +
                        '@Unmapped(source = Unmapped.Level.ERROR) @Reverse Person map(Dto dto);'),
                'public record Person(String name) {}',
                'public class Dto { private String version; private final String name; public Dto(String name) { this.name = name; } ' +
                        'public String getName() { return name; } public String getVersion() { return version; } ' +
                        'public void setVersion(String v) { version = v; } }']) == []
    }

    private static List<String> messages(List<String> declarations) {
        errors(compile([], declarations))
    }

    private static String mapper(String methods) {
        "@Mapper public interface TheMapper { ${methods} }".toString()
    }
}
