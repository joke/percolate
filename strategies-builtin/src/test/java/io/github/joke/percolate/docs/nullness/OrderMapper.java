package io.github.joke.percolate.docs.nullness;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface OrderMapper {

    @Map(target = "trackingCode", source = "form.trackingCode")
    @Map(target = "channel", source = "form.channel", defaultValue = "web")
    @Map(target = "priority", source = "form.level")
    Order map(OrderForm form);

    // Does not accept null, so percolate calls it only for a code that is present.
    default TrackingCode toTrackingCode(String code) {
        return new TrackingCode(code);
    }

    // Accepts null, so percolate always calls it.
    default Priority toPriority(@Nullable Integer level) {
        return level != null && level > 5 ? Priority.HIGH : Priority.NORMAL;
    }
}
// end::mapper[]

// tag::model[]
final class OrderForm {
    private final @Nullable String trackingCode;
    private final @Nullable String channel;
    private final @Nullable Integer level;

    OrderForm(@Nullable String trackingCode, @Nullable String channel, @Nullable Integer level) {
        this.trackingCode = trackingCode;
        this.channel = channel;
        this.level = level;
    }

    public @Nullable String getTrackingCode() {
        return trackingCode;
    }

    public @Nullable String getChannel() {
        return channel;
    }

    public @Nullable Integer getLevel() {
        return level;
    }
}

final class TrackingCode {
    final String value;

    TrackingCode(String value) {
        this.value = value;
    }
}

enum Priority {
    NORMAL,
    HIGH
}

final class Order {
    private final @Nullable TrackingCode trackingCode;
    private final String channel;
    private final Priority priority;

    Order(@Nullable TrackingCode trackingCode, String channel, Priority priority) {
        this.trackingCode = trackingCode;
        this.channel = channel;
        this.priority = priority;
    }

    public @Nullable TrackingCode getTrackingCode() {
        return trackingCode;
    }

    public String getChannel() {
        return channel;
    }

    public Priority getPriority() {
        return priority;
    }
}
// end::model[]
