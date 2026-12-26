package io.github.joke.percolate.docs.subtype;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapSubtype;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface VehicleMapper {

    // A vehicle that is no truck goes to unknown: Vehicle is not sealed, so other subtypes can exist.
    @MapSubtype(source = Truck.class, target = TruckView.class)
    @Map(source = "vehicle", using = "unknown")
    VehicleView map(Vehicle vehicle);

    // A vehicle that is no truck is built from these lines.
    @MapSubtype(source = Truck.class, target = TruckView.class)
    @Map(target = "plate", source = "vehicle.plate")
    VehicleView describe(Vehicle vehicle);

    @Map(target = "plate", source = "truck.plate")
    @Map(target = "load", source = "truck.load")
    TruckView truck(Truck truck);

    default VehicleView unknown(Vehicle vehicle) {
        return new VehicleView("unknown");
    }
}
// end::mapper[]

// tag::model[]
class Vehicle {
    private final String plate;

    Vehicle(String plate) {
        this.plate = plate;
    }

    public String getPlate() {
        return plate;
    }
}

final class Truck extends Vehicle {
    private final int load;

    Truck(String plate, int load) {
        super(plate);
        this.load = load;
    }

    public int getLoad() {
        return load;
    }
}

class VehicleView {
    private final String plate;

    VehicleView(String plate) {
        this.plate = plate;
    }

    public String getPlate() {
        return plate;
    }
}

final class TruckView extends VehicleView {
    private final int load;

    TruckView(String plate, int load) {
        super(plate);
        this.load = load;
    }

    public int getLoad() {
        return load;
    }
}
// end::model[]
