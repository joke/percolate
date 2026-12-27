package io.github.joke.percolate.docs.construction;

import io.github.joke.percolate.Ignore;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface ConstructionMapper {

    // A record: its canonical constructor.
    @Map(target = "name", source = "dto.name")
    @Map(target = "age", source = "dto.age")
    Summary toSummary(PersonDto dto);

    // A class with one constructor with parameters: the constructor, then a setter for each other property.
    @Map(target = "id", source = "dto.name")
    @Map(target = "age", source = "dto.age")
    Ticket toTicket(PersonDto dto);

    // A JavaBean: the constructor without parameters, then setters. nickname keeps its default.
    @Map(target = "name", source = "dto.name")
    @Ignore(target = "nickname")
    Profile toProfile(PersonDto dto);
}
// end::mapper[]

// tag::record[]
record Summary(String name, int age) {}
// end::record[]

// tag::constructor[]
final class Ticket {

    private final String id;

    private int age;

    Ticket(String id) {
        this.id = id;
    }

    public void setAge(int age) {
        this.age = age;
    }

    public String getId() {
        return id;
    }

    public int getAge() {
        return age;
    }
}
// end::constructor[]

// tag::bean[]
class Profile {

    private String name = "";

    private String nickname = "none";

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }
}
// end::bean[]

record PersonDto(String name, int age) {}
