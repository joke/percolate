package io.github.joke.percolate.docs.nullness;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface ShipmentMapper {

    @Map(target = "carrier", source = "form.carrierCode")
    @Map(target = "nextCarrier", source = "form.nextCarrierCode")
    @Map(target = "status", source = "form.statusCode", defaultValue = "UNKNOWN")
    @Map(target = "carriers", source = "form.carrierCodes")
    Shipment map(ShipmentForm form);

    default @Nullable Carrier findCarrier(CarrierCode code) {
        return "DHL".equals(code.value) ? new Carrier("DHL") : null;
    }

    default @Nullable String describe(StatusCode code) {
        return code.value == 1 ? "SENT" : null;
    }
}
// end::mapper[]

// tag::model[]
final class CarrierCode {
    final String value;

    CarrierCode(String value) {
        this.value = value;
    }
}

final class StatusCode {
    final int value;

    StatusCode(int value) {
        this.value = value;
    }
}

final class Carrier {
    final String name;

    Carrier(String name) {
        this.name = name;
    }
}

final class ShipmentForm {
    private final CarrierCode carrierCode;
    private final CarrierCode nextCarrierCode;
    private final StatusCode statusCode;
    private final List<CarrierCode> carrierCodes;

    ShipmentForm(
            CarrierCode carrierCode,
            CarrierCode nextCarrierCode,
            StatusCode statusCode,
            List<CarrierCode> carrierCodes) {
        this.carrierCode = carrierCode;
        this.nextCarrierCode = nextCarrierCode;
        this.statusCode = statusCode;
        this.carrierCodes = carrierCodes;
    }

    public CarrierCode getCarrierCode() {
        return carrierCode;
    }

    public CarrierCode getNextCarrierCode() {
        return nextCarrierCode;
    }

    public StatusCode getStatusCode() {
        return statusCode;
    }

    public List<CarrierCode> getCarrierCodes() {
        return carrierCodes;
    }
}

final class Shipment {
    private final @Nullable Carrier carrier;
    private final Optional<Carrier> nextCarrier;
    private final String status;
    private final List<@Nullable Carrier> carriers;

    Shipment(
            @Nullable Carrier carrier, Optional<Carrier> nextCarrier, String status, List<@Nullable Carrier> carriers) {
        this.carrier = carrier;
        this.nextCarrier = nextCarrier;
        this.status = status;
        this.carriers = carriers;
    }

    public @Nullable Carrier getCarrier() {
        return carrier;
    }

    public Optional<Carrier> getNextCarrier() {
        return nextCarrier;
    }

    public String getStatus() {
        return status;
    }

    public List<@Nullable Carrier> getCarriers() {
        return carriers;
    }
}
// end::model[]
