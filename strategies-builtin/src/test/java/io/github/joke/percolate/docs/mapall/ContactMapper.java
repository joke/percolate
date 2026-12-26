package io.github.joke.percolate.docs.mapall;

import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface ContactMapper {

    // The same as one @Map for name, age and email.
    @MapAll(source = "person")
    Contact map(Person person);
}
// end::mapper[]

// tag::model[]
final class Person {
    private final String name;
    private final int age;
    private final String email;

    Person(String name, int age, String email) {
        this.name = name;
        this.age = age;
        this.email = email;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public String getEmail() {
        return email;
    }
}

final class Contact {
    private final String name;
    private final long age;
    private final String email;

    Contact(String name, long age, String email) {
        this.name = name;
        this.age = age;
        this.email = email;
    }

    String getName() {
        return name;
    }

    long getAge() {
        return age;
    }

    String getEmail() {
        return email;
    }
}
// end::model[]
