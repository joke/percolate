package examples.extending;

import java.time.Duration;

public final class Timer {
    private final Duration timeout;

    public Timer(Duration timeout) {
        this.timeout = timeout;
    }

    public Duration fetchTimeout() {
        return timeout;
    }
}
