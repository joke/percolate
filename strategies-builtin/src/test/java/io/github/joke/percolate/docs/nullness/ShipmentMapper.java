package io.github.joke.percolate.docs.nullness;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface ShipmentMapper {

    @Map(target = "carrier", source = "form.carrierCode")
    @Map(target = "previousCarrier", source = "form.previousCarrierCode")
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
    private final CarrierCode previousCarrierCode;
    private final StatusCode statusCode;
    private final List<CarrierCode> carrierCodes;

    ShipmentForm(
            CarrierCode carrierCode,
            CarrierCode previousCarrierCode,
            StatusCode statusCode,
            List<CarrierCode> carrierCodes) {
        this.carrierCode = carrierCode;
        this.previousCarrierCode = previousCarrierCode;
        this.statusCode = statusCode;
        this.carrierCodes = carrierCodes;
    }

    public CarrierCode getCarrierCode() {
        return carrierCode;
    }

    public CarrierCode getPreviousCarrierCode() {
        return previousCarrierCode;
    }

    public StatusCode getStatusCode() {
        return statusCode;
    }

    public List<CarrierCode> getCarrierCodes() {
        return carrierCodes;
    }
}

final class Shipment {
    private final Carrier carrier;
    private final @Nullable Carrier previousCarrier;
    private final String status;
    private final List<Carrier> carriers;

    Shipment(Carrier carrier, @Nullable Carrier previousCarrier, String status, List<Carrier> carriers) {
        this.carrier = carrier;
        this.previousCarrier = previousCarrier;
        this.status = status;
        this.carriers = carriers;
    }

    public Carrier getCarrier() {
        return carrier;
    }

    public @Nullable Carrier getPreviousCarrier() {
        return previousCarrier;
    }

    public String getStatus() {
        return status;
    }

    public List<Carrier> getCarriers() {
        return carriers;
    }
}
// end::model[]
