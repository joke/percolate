package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated
import static io.github.joke.percolate.matrix.Compilations.run
import static io.github.joke.percolate.matrix.Compilations.warnings

/**
 * The marks for modifiability at the parameters and the result of a method that percolate calls and that a type inherits
 * two times. Each row with a difference runs with both orders of the names of the supertypes, because the name must not
 * decide. The method changes the list that it gets, and the target changes the list that it gets from the result, so the
 * outcome shows what each of them got.
 */
@Tag('integration')
class CalledModifiabilityMatrixSpec extends Specification {

    private static final List<String> MARKS = ['Unmodifiable', 'Immutable', 'UnmodifiableView'].collect {
        '@java.lang.annotation.Target({java.lang.annotation.ElementType.TYPE_USE}) ' +
                "public @interface ${it} {}"
    }

    private static final String SET = 'new HashSet<>(Set.of("a"))'

    private static final String NESTED_SET = 'new HashSet<>(Set.of(new ArrayList<>(List.of("a"))))'

    private static final Map<String, Object> PARTS = [
            'an inner list in an Optional'    : [
                    results: ['Optional<Set<@Unmodifiable List<String>>>', 'Optional<Set<List<String>>>'],
                    value  : "Optional.of(${NESTED_SET})".toString(),
                    target : 'Optional<List<@Unmodifiable List<String>>>',
                    change : 'rows.orElseThrow().get(0)'],
            'an inner list of a nullable list': [
                    results: ['@Nullable Set<@Unmodifiable List<String>>', '@Nullable Set<List<String>>'],
                    value  : NESTED_SET,
                    target : '@Nullable List<@Unmodifiable List<String>>',
                    change : 'rows.get(0)'],
            'a view of an inner list'         : [
                    results: ['Set<@Unmodifiable List<String>>', 'Set<@UnmodifiableView List<String>>'],
                    value  : NESTED_SET,
                    target : 'List<@Unmodifiable List<String>>',
                    change : 'rows.get(0)'],
            'a list at the second depth'      : [
                    results: ['Set<List<@Unmodifiable List<String>>>', 'Set<List<List<String>>>'],
                    value  : 'new HashSet<>(Set.of(List.of(new ArrayList<>(List.of("a")))))',
                    target : 'List<List<@Unmodifiable List<String>>>',
                    change : 'rows.get(0).get(0)'],
            'a value of a map'                : [
                    results: ['java.util.Map<String, @Unmodifiable List<String>>',
                              'java.util.Map<String, List<String>>'],
                    value  : 'new HashMap<>(java.util.Map.of("k", new ArrayList<>(List.of("a"))))',
                    target : 'SortedMap<String, @Unmodifiable List<String>>',
                    change : 'rows.get("k")']]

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

    def 'an unmodifiable inner list of the target is a copy: class #type #ofClass, interface #other #ofInterface'() {
        expect:
        run(usedResult(type, ofClass, NESTED_SET, other, ofInterface, 'List<@Unmodifiable List<String>>',
                'rows.get(0).add("b");'), 'new Source(new Box(1))') == 'throws UnsupportedOperationException'

        where:
        type    | other   | ofClass                          | ofInterface
        'Alpha' | 'Beta'  | 'Set<@Unmodifiable List<String>>' | 'Set<List<String>>'
        'Beta'  | 'Alpha' | 'Set<@Unmodifiable List<String>>' | 'Set<List<String>>'
        'Alpha' | 'Beta'  | 'Set<List<String>>'              | 'Set<@Unmodifiable List<String>>'
        'Beta'  | 'Alpha' | 'Set<List<String>>'              | 'Set<@Unmodifiable List<String>>'
    }

    def 'a changeable inner list of the target is a copy: class #type #ofClass, interface #other #ofInterface'() {
        expect:
        run(usedResult(type, ofClass, 'Set.of(List.of("a"))', other, ofInterface, 'List<List<String>>',
                'rows.get(0).add("b");'), 'new Source(new Box(1))') == 'Dto[rows=[[a, b]]]'

        where:
        type    | other   | ofClass                          | ofInterface
        'Alpha' | 'Beta'  | 'Set<@Unmodifiable List<String>>' | 'Set<List<String>>'
        'Beta'  | 'Alpha' | 'Set<@Unmodifiable List<String>>' | 'Set<List<String>>'
        'Alpha' | 'Beta'  | 'Set<List<String>>'              | 'Set<@Unmodifiable List<String>>'
        'Beta'  | 'Alpha' | 'Set<List<String>>'              | 'Set<@Unmodifiable List<String>>'
    }

    // A copy would be wrapped and refuse the change.
    def 'equal marks at an inner list pass it on: class #type, interface #other'() {
        expect:
        run(usedResult(type, 'Set<@Unmodifiable List<String>>', NESTED_SET, other, 'Set<@Immutable List<String>>',
                'List<@Unmodifiable List<String>>', 'rows.get(0).add("b");'), 'new Source(new Box(1))') ==
                'Dto[rows=[[a, b]]]'

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a different mark at #shape gives a copy: class #type #ofClass, interface #other #ofInterface'() {
        expect:
        run(usedResult(type, ofClass, value, other, ofInterface, target, "${change}.add(\"b\");"),
                'new Source(new Box(1))') == 'throws UnsupportedOperationException'

        where:
        [shape, type, reversed] << [
                ['an inner list in an Optional', 'an inner list of a nullable list', 'a view of an inner list',
                 'a list at the second depth', 'a value of a map'],
                ['Alpha', 'Beta'],
                [false, true]].combinations()
        other = type == 'Alpha' ? 'Beta' : 'Alpha'
        marks = PARTS[shape]
        ofClass = marks.results[reversed ? 1 : 0]
        ofInterface = marks.results[reversed ? 0 : 1]
        value = marks.value
        target = marks.target
        change = marks.change
    }

    // The method can give a list that can be changed, and the target gets this object with its inner lists.
    def 'a result with the type of the target is used as it is: class #type #ofClass, interface #other #ofInterface'() {
        expect:
        run(usedResult(type, ofClass, 'new ArrayList<>(List.of(new ArrayList<>(List.of("a"))))', other, ofInterface,
                'List<@Unmodifiable List<String>>', 'rows.get(0).add("b");'), 'new Source(new Box(1))') ==
                'Dto[rows=[[a, b]]]'

        where:
        type    | other   | ofClass                            | ofInterface
        'Alpha' | 'Beta'  | 'List<@Unmodifiable List<String>>' | 'List<List<String>>'
        'Beta'  | 'Alpha' | 'List<@Unmodifiable List<String>>' | 'List<List<String>>'
        'Alpha' | 'Beta'  | 'List<List<String>>'               | 'List<@Unmodifiable List<String>>'
        'Beta'  | 'Alpha' | 'List<List<String>>'               | 'List<@Unmodifiable List<String>>'
    }

    // The interface writes a wildcard around the inner list, so its type arguments are one level deeper. A copy would
    // refuse the change.
    def 'equal marks beside a wildcard pass the inner list on: class #type, interface #other'() {
        expect:
        run(usedResult(type, 'Set<@Unmodifiable List<String>>', NESTED_SET, other,
                'Collection<? extends @Unmodifiable List<String>>', 'List<@Unmodifiable List<String>>',
                'rows.get(0).add("b");'), 'new Source(new Box(1))') == 'Dto[rows=[[a, b]]]'

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a used type with two interfaces generates the same code for both orders: #first and #second'() {
        expect:
        resultCode(first, second, target) == resultCode(second, first, target)

        where:
        first                             | second              | target
        'Set<@Unmodifiable List<String>>' | 'Set<List<String>>' | 'List<@Unmodifiable List<String>>'
        'Set<@Unmodifiable List<String>>' | 'Set<List<String>>' | 'List<List<String>>'
        '@Unmodifiable List<String>'      | 'List<String>'      | 'List<String>'
        '@Unmodifiable List<String>'      | 'List<String>'      | '@Unmodifiable List<String>'
        '@UnmodifiableView List<String>'  | '@Immutable List<String>' | '@Unmodifiable List<String>'
        '@Unmodifiable SortedSet<String>' | 'SortedSet<String>' | 'Optional<SortedSet<String>>'
        '@Nullable @Unmodifiable SortedMap<String, String>' | '@Nullable SortedMap<String, String>' |
                'Optional<SortedMap<String, String>>'
        'List<@Unmodifiable List<String>>' | 'List<List<String>>' | 'List<@Unmodifiable List<String>>'
    }

    // The method can give a list that can be changed, and the target gets this object.
    def 'a mark at the result itself keeps the result as it is: class #type #ofClass, interface #other #ofInterface'() {
        expect:
        run(usedResult(type, ofClass, 'new ArrayList<>(List.of("a"))', other, ofInterface, target,
                'rows.add("b");'), 'new Source(new Box(1))') == 'Dto[rows=[a, b]]'

        where:
        type    | other   | ofClass                      | ofInterface                  | target
        'Alpha' | 'Beta'  | '@Unmodifiable List<String>' | 'List<String>'               | 'List<String>'
        'Beta'  | 'Alpha' | '@Unmodifiable List<String>' | 'List<String>'               | 'List<String>'
        'Alpha' | 'Beta'  | 'List<String>'               | '@Unmodifiable List<String>' | 'List<String>'
        'Beta'  | 'Alpha' | 'List<String>'               | '@Unmodifiable List<String>' | 'List<String>'
        'Alpha' | 'Beta'  | '@Unmodifiable List<String>' | 'List<String>'               | '@Unmodifiable List<String>'
        'Beta'  | 'Alpha' | '@Unmodifiable List<String>' | 'List<String>'               | '@Unmodifiable List<String>'
    }

    // A sorted map with a mark is copied, so a mark that only one declaration has must not count.
    def 'a sorted map of one of two marks is not copied on a longer route: #first and #second'() {
        expect:
        !resultCode(first, second, 'Optional<SortedMap<String, String>>').contains('TreeMap')

        where:
        first                                               | second
        '@Nullable @Unmodifiable SortedMap<String, String>' | '@Nullable SortedMap<String, String>'
        '@Nullable SortedMap<String, String>'               | '@Nullable @Unmodifiable SortedMap<String, String>'
    }

    // A used type that inherits the method that gives the result from two interfaces. Alpha declares first.
    private static String resultCode(final String first, final String second, final String target) {
        def compilation = compile(['-Apercolate.component.model=jakarta'], [
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "rows", source = "source.box", using = "read") Dto map(Source source); }',
                'public interface Service extends Alpha, Beta {}',
                "public interface Alpha { ${first} read(Box box); }".toString(),
                "public interface Beta { ${second} read(Box box); }".toString(),
                'public record Box(int size) {}',
                'public record Source(Box box) {}',
                "public record Dto(${target} rows) {}".toString()] + MARKS)
        assert errors(compilation) == []
        assert warnings(compilation) == []
        generated(compilation)
    }

    // A used class that inherits the method that gives the result from a class and an interface.
    private static List<String> usedResult(
            final String type, final String ofClass, final String value, final String other, final String ofInterface,
            final String target, final String change) {
        [
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "rows", source = "source.box", using = "read") Dto map(Source source); }',
                "public class Service extends ${type} implements ${other} {}".toString(),
                "public class ${type} { public ${ofClass} read(Box box) { return ${value}; } }".toString(),
                "public interface ${other} { ${ofInterface} read(Box box); }".toString(),
                'public record Box(int size) {}',
                'public record Source(Box box) {}',
                "public record Dto(${target} rows) { public Dto { ${change} } }".toString()] + MARKS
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
