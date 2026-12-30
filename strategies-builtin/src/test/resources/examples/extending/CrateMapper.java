package examples.extending;

import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Optional;

// tag::mapper[]
@Mapper
public interface CrateMapper {

    List<Optional<Crate<String>>> pack(List<String> names);
}
// end::mapper[]

interface Crate<T> {

    <R> Crate<R> map(java.util.function.Function<T, R> mapper);
}

final class CrateImpl<T> implements Crate<T> {

    private final T value;

    CrateImpl(T value) {
        this.value = value;
    }

    static <T> Crate<T> ofNullable(T value) {
        return new CrateImpl<>(value);
    }

    @Override
    public <R> Crate<R> map(java.util.function.Function<T, R> mapper) {
        return new CrateImpl<>(mapper.apply(value));
    }
}
