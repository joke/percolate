package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated
import static io.github.joke.percolate.matrix.Compilations.run
import static io.github.joke.percolate.matrix.Compilations.warnings

/**
 * The marks for modifiability at the parameters of a method that percolate calls and that a type inherits two times.
 * Each row with a difference runs with both orders of the names of the supertypes, because the name must not decide.
 * The method changes the list that it gets, so the outcome shows what it got.
 */
@Tag('integration')
class CalledModifiabilityMatrixSpec extends Specification {

    private static final List<String> MARKS = ['Unmodifiable', 'Immutable'].collect {
        '@java.lang.annotation.Target({java.lang.annotation.ElementType.TYPE_USE}) ' +
                "public @interface ${it} {}"
    }

    private static final String SET = 'new HashSet<>(Set.of("a"))'

    private static final String NESTED_SET = 'new HashSet<>(Set.of(new ArrayList<>(List.of("a"))))'

    private static final String CHANGE = 'list.add("b"); return new Box(list.size());'

    private static final String CHANGE_PART = 'list.get(0).add("b"); return new Box(list.get(0).size());'

    def 'a used type gets #outcome: class #type marks #ofClass, interface #other marks #ofInterface'() {
        expect:
        run(usedType(type, "${ofClass} List<String> list", CHANGE, other, "${ofInterface} List<String> list") +
                ['public record Source(Set<String> titles) {}'], "new Source(${SET})") == outcome

        where:
        type    | other   | ofClass         | ofInterface     | outcome
        'Alpha' | 'Beta'  | '@Unmodifiable' | ''              | 'Dto[box=Box[size=2]]'
        'Beta'  | 'Alpha' | '@Unmodifiable' | ''              | 'Dto[box=Box[size=2]]'
        'Alpha' | 'Beta'  | ''              | '@Unmodifiable' | 'Dto[box=Box[size=2]]'
        'Beta'  | 'Alpha' | ''              | '@Unmodifiable' | 'Dto[box=Box[size=2]]'
        'Alpha' | 'Beta'  | '@Unmodifiable' | '@Immutable'    | 'throws UnsupportedOperationException'
        'Beta'  | 'Alpha' | '@Unmodifiable' | '@Immutable'    | 'throws UnsupportedOperationException'
    }

    def 'a used type can change an inner list: class #type marks #ofClass, interface #other marks #ofInterface'() {
        expect:
        run(usedType(type, "List<${ofClass} List<String>> list", CHANGE_PART,
                other, "List<${ofInterface} List<String>> list") +
                ['public record Source(Set<List<String>> titles) {}'], "new Source(${NESTED_SET})") ==
                'Dto[box=Box[size=2]]'

        where:
        type    | other   | ofClass         | ofInterface
        'Alpha' | 'Beta'  | '@Unmodifiable' | ''
        'Beta'  | 'Alpha' | '@Unmodifiable' | ''
        'Alpha' | 'Beta'  | ''              | '@Unmodifiable'
        'Beta'  | 'Alpha' | ''              | '@Unmodifiable'
    }

    // The argument for each parameter is the parameter of the mapper with the same name.
    def 'a method with several parameters gets a list that it can change: class #type, interface #other'() {
        expect:
        run([
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", using = "box") Dto map(Set<String> first, Set<String> second); }',
                "public class Service extends ${type} implements ${other} {}".toString(),
                ("public class ${type} { public Box box(${ofClass} List<String> first, " +
                        'List<String> second) { first.add("b"); return new Box(first.size()); } }').toString(),
                "public interface ${other} { Box box(${ofInterface} List<String> first, List<String> second); }"
                        .toString(),
                'public record Box(int size) {}',
                'public record Dto(Box box) {}'] + MARKS, "${SET}, ${SET}") == 'Dto[box=Box[size=2]]'

        where:
        type    | other   | ofClass         | ofInterface
        'Alpha' | 'Beta'  | '@Unmodifiable' | ''
        'Beta'  | 'Alpha' | '@Unmodifiable' | ''
        'Alpha' | 'Beta'  | ''              | '@Unmodifiable'
        'Beta'  | 'Alpha' | ''              | '@Unmodifiable'
    }

    def 'a method of the mapper itself: class #type marks #ofClass, interface #other marks #ofInterface'() {
        expect:
        run([
                ("@Mapper public abstract class TheMapper extends ${type} implements ${other} { " +
                        '@Map(target = "box", source = "source.titles", using = "box") ' +
                        'public abstract Dto map(Source source); }').toString(),
                "public class ${type} { public Box box(${ofClass} List<String> list) { ${CHANGE} } }".toString(),
                "public interface ${other} { Box box(${ofInterface} List<String> list); }".toString(),
                'public record Box(int size) {}',
                'public record Source(Set<String> titles) {}',
                'public record Dto(Box box) {}'] + MARKS, "new Source(${SET})") == 'Dto[box=Box[size=2]]'

        where:
        type    | other   | ofClass         | ofInterface
        'Alpha' | 'Beta'  | '@Unmodifiable' | ''
        'Beta'  | 'Alpha' | '@Unmodifiable' | ''
        'Alpha' | 'Beta'  | ''              | '@Unmodifiable'
        'Beta'  | 'Alpha' | ''              | '@Unmodifiable'
    }

    // A used class cannot inherit two bodies from two interfaces, so these rows compare the generated code.
    def 'two interfaces of a used type with the marks #first and #second give #wrappers wrapper'() {
        def compilation = compile(['-Apercolate.component.model=jakarta'], [
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", source = "source.titles", using = "box") Dto map(Source source); }',
                'public interface Service extends Alpha, Beta {}',
                "public interface Alpha { Box box(${first} List<String> list); }".toString(),
                "public interface Beta { Box box(${second} List<String> list); }".toString(),
                'public record Box(int size) {}',
                'public record Source(Set<String> titles) {}',
                'public record Dto(Box box) {}'] + MARKS)

        expect:
        errors(compilation) == []
        warnings(compilation) == []
        generated(compilation).count('unmodifiableList(') == wrappers

        where:
        first           | second          | wrappers
        '@Unmodifiable' | ''              | 0
        ''              | '@Unmodifiable' | 0
        '@Unmodifiable' | '@Immutable'    | 1
        '@Immutable'    | '@Unmodifiable' | 1
    }

    def 'the one declaration of a method has its mark'() {
        expect:
        run([
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", source = "source.titles", using = "box") Dto map(Source source); }',
                "public class Service { public Box box(@Unmodifiable List<String> list) { ${CHANGE} } }".toString(),
                'public record Box(int size) {}',
                'public record Source(Set<String> titles) {}',
                'public record Dto(Box box) {}'] + MARKS, "new Source(${SET})") ==
                'throws UnsupportedOperationException'
    }

    // A used class that inherits one method from a class and an interface.
    private static List<String> usedType(
            final String type, final String ofClass, final String body, final String other, final String ofInterface) {
        [
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", source = "source.titles", using = "box") Dto map(Source source); }',
                "public class Service extends ${type} implements ${other} {}".toString(),
                "public class ${type} { public Box box(${ofClass}) { ${body} } }".toString(),
                "public interface ${other} { Box box(${ofInterface}); }".toString(),
                'public record Box(int size) {}',
                'public record Dto(Box box) {}'] + MARKS
    }
}
