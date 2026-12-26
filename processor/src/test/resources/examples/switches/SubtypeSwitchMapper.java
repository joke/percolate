package examples.switches;

import io.github.joke.percolate.MapSubtype;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface SubtypeSwitchMapper {

    @MapSubtype(source = Dog.class, target = String.class)
    @MapSubtype(source = Cat.class, target = String.class)
    String map(Pet pet);

    default String dog(Dog dog) {
        return "dog";
    }

    default String cat(Cat cat) {
        return "cat";
    }
}
// end::mapper[]

sealed interface Pet permits Dog, Cat {}

final class Dog implements Pet {}

final class Cat implements Pet {}
