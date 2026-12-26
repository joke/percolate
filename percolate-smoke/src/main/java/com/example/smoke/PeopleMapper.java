package com.example.smoke;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

// Needs the reactor module for Mono and Flux, and the reactor-blocking module to read a Flux into a List. A successful
// build proves that both load on the annotationProcessor classpath beside the starter.
@Mapper
public interface PeopleMapper {

    @Map(target = "firstName", source = "person.firstName")
    @Map(target = "age", source = "person.age")
    Human map(Person person);

    Mono<Human> later(Mono<Person> person);

    List<Human> all(Flux<Person> people);
}
