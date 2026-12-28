package io.github.joke.percolate.docs.merging;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface CityMapper {

    @MapAll(source = "patch", over = "current")
    @MapAll(target = "address", source = "current.address")
    @Map(target = "address.city", source = "patch.city")
    Contact apply(Contact current, CityPatch patch);
}
// end::mapper[]

// tag::model[]
final class CityPatch {
    private final String name;
    private final String city;

    CityPatch(String name, String city) {
        this.name = name;
        this.city = city;
    }

    public String getName() {
        return name;
    }

    public String getCity() {
        return city;
    }
}
// end::model[]
