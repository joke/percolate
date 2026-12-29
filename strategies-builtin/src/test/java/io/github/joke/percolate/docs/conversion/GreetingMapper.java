package io.github.joke.percolate.docs.conversion;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface GreetingMapper {

    // The declared type of `pet` is `Duck`, so percolate calls the method for a `Duck`.
    @Map(using = "greet")
    String duck(Duck pet, String owner);

    // The declared type is `Pet`, so percolate calls the method for a `Pet`, also if a `Duck` arrives.
    @Map(using = "greet")
    String pet(Pet pet, String owner);

    default String greet(Pet pet, String owner) {
        return "Hello, pet of " + owner;
    }

    default String greet(Duck pet, String owner) {
        return "Quack, duck of " + owner;
    }
}
// end::mapper[]

// tag::model[]
class Pet {}

final class Duck extends Pet {}
// end::model[]
