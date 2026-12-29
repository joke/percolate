package examples.extending;

public interface Tagged<T> {

    String tag();

    T value();

    static <T> Tagged<T> of(String tag, T value) {
        return new Tagged<>() {
            @Override
            public String tag() {
                return tag;
            }

            @Override
            public T value() {
                return value;
            }
        };
    }
}
