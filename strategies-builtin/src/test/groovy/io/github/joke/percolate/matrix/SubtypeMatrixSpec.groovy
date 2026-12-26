package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * {@code @MapSubtype} at each source level: the value of each declared subtype takes its branch, and each other value
 * takes what the author declared for it.
 */
@Tag('integration')
class SubtypeMatrixSpec extends Specification {

    private static final String BRANCHES =
            '@MapSubtype(source = Dog.class, target = DogDto.class) ' +
            '@MapSubtype(source = Cat.class, target = CatDto.class) '

    private static final String CAT = '@Map(target = "name", source = "cat.name") CatDto cat(Cat cat); '

    private static final String METHODS = '@Map(target = "name", source = "dog.name") ' +
            '@Map(target = "barks", source = "dog.barks") DogDto dog(Dog dog); ' + CAT

    private static final List<String> ANIMALS = [
            'public class Animal { public String getName() { return "animal"; } }',
            'public class Dog extends Animal { public String getName() { return "dog"; } public int getBarks() { return 3; } }',
            'public class Puppy extends Dog { public String getName() { return "puppy"; } }',
            'public class Cat extends Animal { public String getName() { return "cat"; } }',
            'public class AnimalDto { public final String text; public AnimalDto(String name) { text = name; } ' +
                    'public String toString() { return "animal " + text; } }',
            'public class DogDto extends AnimalDto { public DogDto(String name, int barks) { super(name + barks); } ' +
                    'public String toString() { return "dog " + text; } }',
            'public class CatDto extends AnimalDto { public CatDto(String name) { super(name); } ' +
                    'public String toString() { return "cat " + text; } }',
    ]

    private static final List<String> SHAPES = [
            'public sealed interface Shape permits Circle, Square {}',
            'public final class Circle implements Shape { public int getSize() { return 1; } }',
            'public final class Square implements Shape { public int getSize() { return 2; } }',
            'public class Figure { public final String text; public Figure(int size) { text = "" + size; } ' +
                    'public String toString() { return "figure " + text; } }',
    ]

    static MapperRunner runner(int release, String style = 'AUTO') {
        new MapperRunner({ List<JavaFileObject> sources ->
            PercolateCompiler.compileWith(
                    ['--release', "${release}".toString(), "-Apercolate.switch.style=${style}".toString()],
                    sources as JavaFileObject[])
        })
    }

    def 'the branch of the subtype of the value maps it at release #release with the style #style'() {
        def mapper = '@Mapper public interface TheMapper { ' + METHODS + BRANCHES +
                '@Map(target = "name", source = "a.name") AnimalDto map(Animal a); }'
        def runner = runner(release, style)

        expect:
        runner.run([mapper] + ANIMALS, 'map', 'new Dog()') == 'dog dog3'
        runner.run([mapper] + ANIMALS, 'map', 'new Puppy()') == 'dog puppy3'
        runner.run([mapper] + ANIMALS, 'map', 'new Cat()') == 'cat cat'
        runner.run([mapper] + ANIMALS, 'map', 'new Animal()') == 'animal animal'

        where:
        [release, style] << [[11, 17, 21], ['AUTO', 'CLASSIC', 'ARROW']].combinations()
    }

    def 'a covered sealed type needs no other declaration at release #release with the style #style'() {
        def mapper = '@Mapper public interface TheMapper { ' +
                '@Map(target = "size", source = "circle.size") Figure circle(Circle circle); ' +
                '@Map(target = "size", source = "square.size") Figure square(Square square); ' +
                '@MapSubtype(source = Circle.class, target = Figure.class) ' +
                '@MapSubtype(source = Square.class, target = Figure.class) Figure map(Shape shape); }'
        def runner = runner(release, style)

        expect:
        runner.run([mapper] + SHAPES, 'map', 'new Circle()') == 'figure 1'
        runner.run([mapper] + SHAPES, 'map', 'new Square()') == 'figure 2'

        where:
        [release, style] << [[17, 21], ['AUTO', 'CLASSIC', 'ARROW']].combinations()
    }

    def 'a value without a branch takes #otherwise at release #release'() {
        def mapper = "@Mapper public interface TheMapper { ${METHODS} ${BRANCHES} ${method} }"

        expect:
        runner(release).run([mapper] + ANIMALS, 'map', 'new Animal()') == expected
        runner(release).run([mapper] + ANIMALS, 'map', 'new Dog()') == (expected == 'refused' ? 'refused' : 'dog dog3')

        where:
        [release, row] << [[11, 17, 21], [
                ['a using method',
                 '@Map(source = "a", using = "other") AnimalDto map(Animal a); ' +
                         'default AnimalDto other(Animal a) { return new AnimalDto("other"); }',
                 'animal other'],
                ['a method for the types',
                 'AnimalDto map(Animal a); @Map(target = "name", source = "a.name") AnimalDto plain(Animal a);',
                 'refused'],
        ]].combinations()
        otherwise = row[0]
        method = row[1]
        expected = row[2]
    }

    def 'an absent value is absent at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' + METHODS + BRANCHES +
                '@Map(target = "name", source = "a.name") @Nullable AnimalDto map(@Nullable Animal a); }'

        expect:
        runner(release).run([mapper] + ANIMALS, 'map', '(Object) null') == 'null'
        runner(release).run([mapper] + ANIMALS, 'map', 'new Cat()') == 'cat cat'

        where:
        release << [11, 17, 21]
    }

    def 'the branches apply to each element and to a property at release #release with the style #style'() {
        def mapper = '@Mapper public interface TheMapper { ' + METHODS + BRANCHES +
                '@Map(target = "name", source = "a.name") AnimalDto map(Animal a); ' +
                'List<AnimalDto> all(List<Animal> animals); ' +
                'List<@Nullable AnimalDto> some(List<@Nullable Animal> animals); ' +
                '@Map(target = "pet", source = "house.pet") Home home(House house); ' +
                '@Map(target = "pet", source = "house.pet") Kennel kennel(Kenneled house); }'
        def house = 'public class House { public Animal getPet() { return new Puppy(); } }'
        def home = 'public class Home { public final AnimalDto pet; public Home(AnimalDto pet) { this.pet = pet; } ' +
                'public String toString() { return "home of " + pet; } }'
        def kenneled = 'public class Kenneled { public @Nullable Animal getPet() { return null; } }'
        def kennel = 'public class Kennel { public final @Nullable AnimalDto pet; ' +
                'public Kennel(@Nullable AnimalDto pet) { this.pet = pet; } ' +
                'public String toString() { return "kennel of " + pet; } }'
        def sources = [mapper, house, home, kenneled, kennel] + ANIMALS
        def runner = runner(release, style)

        expect:
        runner.run(sources, 'all', 'List.of(new Cat(), new Dog(), new Animal())') == '[cat cat, dog dog3, animal animal]'
        runner.run(sources, 'some', 'Arrays.asList(new Cat(), null)') == '[cat cat, null]'
        runner.run(sources, 'home', 'new House()') == 'home of dog puppy3'
        runner.run(sources, 'kennel', 'new Kenneled()') == 'kennel of null'

        where:
        [release, style] << [[11, 17, 21], ['AUTO', 'CLASSIC']].combinations()
    }

    def 'parts of the target and a method of a used type decide for each value at release #release'() {
        def mapper = '@Mapper(uses = Shared.class) public interface TheMapper { ' + BRANCHES +
                '@Map(target = "name", source = "a.name") AnimalDto map(Animal a); }'
        def shared = 'public class Shared { public DogDto dog(Dog dog) { return new DogDto("shared " + dog.getName(), 1); } ' +
                'public CatDto cat(Cat cat) { return new CatDto("shared " + cat.getName()); } }'

        expect:
        runner(release).run([mapper, shared] + ANIMALS, 'map', 'new Dog()') == 'dog shared dog1'
        runner(release).run([mapper, shared] + ANIMALS, 'map', 'new Animal()') == 'animal animal'

        where:
        release << [11, 21]
    }

    def 'the most specific branch applies at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' + METHODS +
                'default DogDto puppy(Puppy puppy) { return new DogDto("young", 0); } ' +
                '@MapSubtype(source = Dog.class, target = DogDto.class) ' +
                '@MapSubtype(source = Puppy.class, target = DogDto.class) ' +
                '@Map(target = "name", source = "a.name") AnimalDto map(Animal a); }'

        expect:
        runner(release).run([mapper] + ANIMALS, 'map', 'new Puppy()') == 'dog young0'
        runner(release).run([mapper] + ANIMALS, 'map', 'new Dog()') == 'dog dog3'

        where:
        release << [11, 17, 21]
    }

    def 'of two unrelated types the first declared one applies at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' +
                'default String swims(Swims value) { return "swims"; } ' +
                'default String flies(Flies value) { return "flies"; } ' +
                'default String other(Object value) { return "other"; } ' +
                '@MapSubtype(source = Swims.class, target = String.class) ' +
                '@MapSubtype(source = Flies.class, target = String.class) ' +
                '@Map(source = "value", using = "other") String map(Object value); }'
        def duck = 'public class Duck implements Swims, Flies {}'

        expect:
        runner(release).run([mapper, 'public interface Swims {}', 'public interface Flies {}', duck],
                'map', 'new Duck()') == 'swims'

        where:
        release << [11, 21]
    }

    def 'equal types: the branch is used, and each other value as it is, at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' +
                'default Puppy puppy(Dog dog) { return new Puppy(); } ' +
                '@MapSubtype(source = Dog.class, target = Puppy.class) ' +
                '@Map(source = "animal") Animal copy(Animal animal); ' +
                'default String run(Animal animal) { return copy(animal).getName(); } }'

        expect:
        runner(release).run([mapper] + ANIMALS, 'run', 'new Dog()') == 'puppy'
        runner(release).run([mapper] + ANIMALS, 'run', 'new Cat()') == 'cat'

        where:
        release << [11, 21]
    }

    def 'a sealed type below a sealed type is covered by its subtypes at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' +
                'default String circle(Circle c) { return "circle"; } ' +
                'default String square(Square s) { return "square"; } ' +
                '@MapSubtype(source = Circle.class, target = String.class) ' +
                '@MapSubtype(source = Square.class, target = String.class) String map(Root value); }'
        def shapes = ['public sealed interface Root permits Shape {}',
                      'public sealed interface Shape extends Root permits Circle, Square {}',
                      'public final class Circle implements Shape {}',
                      'public final class Square implements Shape {}']

        expect:
        runner(release).run([mapper] + shapes, 'map', 'new Square()') == 'square'

        where:
        release << [17, 21]
    }

    def 'a source path is read once and a parameter keeps its value at release #release'() {
        def mapper = '@Mapper public abstract class TheMapper { ' +
                '@Map(target = "name", source = "cat.name") public abstract CatDto cat(Cat cat); ' + BRANCHES +
                '@Map(source = "owner.pet", using = "other") public abstract AnimalDto map(Owner owner, @Ambient String dog); ' +
                '@Map(target = "name", source = "dog") @Map(target = "barks", source = "source.barks") ' +
                'abstract DogDto convert(Dog source, @Ambient String dog); ' +
                'AnimalDto other(Animal a) { return new AnimalDto("other " + a.getName()); } }'
        def owner = 'public class Owner { private int reads; ' +
                'public Animal getPet() { return reads++ == 0 ? new Dog() : new Animal(); } }'

        expect:
        runner(release).run([mapper, owner] + ANIMALS, 'map', 'new Owner(), "rex"') == 'dog rex3'

        where:
        release << [11, 21]
    }

    def 'branches in a mapping that can be absent are a helper at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' + CAT + BRANCHES +
                '@Map(target = "name", source = "a.name") @Nullable AnimalDto map(@Nullable Animal a, @Ambient String tag); ' +
                '@Map(target = "name", source = "tag") @Map(target = "barks", source = "source.barks") ' +
                'DogDto convert(Dog source, @Ambient String tag); }'

        expect:
        runner(release).run([mapper] + ANIMALS, 'map', 'new Dog(), "rex"') == 'dog rex3'
        runner(release).run([mapper] + ANIMALS, 'map', '(Animal) null, "rex"') == 'null'

        where:
        release << [11, 21]
    }

    def 'a value that only the other values need is not read for a branch at release #release'() {
        def nodes = ['public class Node { public String getName() { return "node"; } }',
                     'public class Leaf extends Node { public String getName() { throw new IllegalStateException(); } }']
        def parts = '@Mapper public interface TheMapper { ' +
                'default Label leaf(Leaf leaf) { return new Label("leaf"); } ' +
                '@MapSubtype(source = Leaf.class, target = Label.class) ' +
                '@Map(target = "text", source = "node.name") Label map(Node node); }'
        def label = 'public class Label { private final String text; public Label(String text) { this.text = text; } ' +
                'public String toString() { return text; } }'

        expect:
        runner(release).run([parts, label] + nodes, 'map', 'new Leaf()') == 'leaf'
        runner(release).run([parts, label] + nodes, 'map', 'new Node()') == 'node'

        where:
        release << [11, 21]
    }

    def 'a branch to the target of the method calls the method for its pair at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' +
                'default AnimalDto dog(Dog dog) { return new AnimalDto("own"); } ' +
                '@MapSubtype(source = Dog.class, target = AnimalDto.class) ' +
                '@Map(target = "name", source = "a.name") AnimalDto map(Animal a); }'

        expect:
        runner(release).run([mapper] + ANIMALS, 'map', 'new Dog()') == 'animal own'

        where:
        release << [11, 21]
    }

    def 'a source without using only says which value the branches read at release #release'() {
        def mapper = '@Mapper public interface TheMapper { ' +
                '@Map(target = "size", source = "circle.size") Figure circle(Circle circle); ' +
                '@MapSubtype(source = Circle.class, target = Figure.class) ' +
                '@MapSubtype(source = Square.class, target = Figure.class) ' +
                '@Map(source = "holder.shape") Figure map(Holder holder); ' +
                '@Map(target = "size", source = "square.size") Figure square(Square square); }'
        def holder = 'public class Holder { public Shape getShape() { return new Square(); } }'

        expect:
        runner(release).run([mapper, holder] + SHAPES, 'map', 'new Holder()') == 'figure 2'

        where:
        release << [17, 21]
    }
}
