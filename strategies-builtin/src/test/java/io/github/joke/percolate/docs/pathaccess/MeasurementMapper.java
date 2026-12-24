package io.github.joke.percolate.docs.pathaccess;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface MeasurementMapper {

    @Map(target = "celsius", source = "measurement.celsius")
    MeasurementView map(Measurement measurement);
}
// end::mapper[]

// tag::model[]
final class Measurement {
    public final int celsius;

    Measurement(int celsius) {
        this.celsius = celsius;
    }

    // A text for the user interface.
    public String getCelsius() {
        return celsius + " °C";
    }
}

final class MeasurementView {
    private final int celsius;

    MeasurementView(int celsius) {
        this.celsius = celsius;
    }

    public int getCelsius() {
        return celsius;
    }
}
// end::model[]
