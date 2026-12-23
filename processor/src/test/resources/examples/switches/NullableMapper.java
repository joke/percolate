package examples.switches;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import org.jspecify.annotations.NullMarked;

// tag::mapper[]
@Mapper
@NullMarked
public interface NullableMapper {

    // trackingCode is annotated with a THIRD-PARTY @Nullable (examples.switches.CustomNullable), not jspecify's.
    // Percolate only recognises it as a nullness marker when it is registered via percolate.nullable.annotations.
    @Map(target = "trackingCode", source = "form.trackingCode")
    Shipment map(ShipmentForm form);

    default TrackingCode toTrackingCode(String code) {
        return new TrackingCode(code);
    }
}
// end::mapper[]

// tag::model[]
@NullMarked
final class TrackingCode {
    final String value;

    TrackingCode(String value) {
        this.value = value;
    }
}

@NullMarked
final class ShipmentForm {
    private final @CustomNullable String trackingCode;

    ShipmentForm(@CustomNullable String trackingCode) {
        this.trackingCode = trackingCode;
    }

    public @CustomNullable String getTrackingCode() {
        return trackingCode;
    }
}

@NullMarked
final class Shipment {
    private final @CustomNullable TrackingCode trackingCode;

    Shipment(@CustomNullable TrackingCode trackingCode) {
        this.trackingCode = trackingCode;
    }

    public @CustomNullable TrackingCode getTrackingCode() {
        return trackingCode;
    }
}
// end::model[]
