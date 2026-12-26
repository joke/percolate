package io.github.joke.percolate.docs.construction;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface FactoryMapper {

    // Temperature has two constructors, so percolate does not choose one. A method of your own creates it.
    @Map(target = "", source = "dto.degrees")
    Temperature toTemperature(ReadingDto dto);

    default Temperature create(double degrees) {
        return new Temperature(degrees, "C");
    }
}
// end::mapper[]

final class Temperature {

    private final double degrees;

    private final String unit;

    Temperature(double degrees) {
        this(degrees, "K");
    }

    Temperature(double degrees, String unit) {
        this.degrees = degrees;
        this.unit = unit;
    }

    public double getDegrees() {
        return degrees;
    }

    public String getUnit() {
        return unit;
    }
}

record ReadingDto(double degrees) {}
