package io.github.joke.percolate.docs.subtype;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapSubtype;
import io.github.joke.percolate.Mapper;
import java.util.List;

// tag::mapper[]
@Mapper
public interface PetMapper {

    @MapSubtype(source = DogDto.class, target = Dog.class)
    @MapSubtype(source = CatDto.class, target = Cat.class)
    Pet map(PetDto pet);

    // Each element takes the branch for its subtype, because it goes through map.
    List<Pet> all(List<PetDto> pets);

    @Map(target = "name", source = "dog.name")
    Dog dog(DogDto dog);

    @Map(target = "name", source = "cat.name")
    Cat cat(CatDto cat);
}
// end::mapper[]

// tag::model[]
sealed interface PetDto permits DogDto, CatDto {}

final class DogDto implements PetDto {
    private final String name;

    DogDto(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}

final class CatDto implements PetDto {
    private final String name;

    CatDto(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}

interface Pet {
    String getName();
}

final class Dog implements Pet {
    private final String name;

    Dog(String name) {
        this.name = name;
    }

    @Override
    public String getName() {
        return name;
    }
}

final class Cat implements Pet {
    private final String name;

    Cat(String name) {
        this.name = name;
    }

    @Override
    public String getName() {
        return name;
    }
}
// end::model[]
