package examples.extending;

import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface TaggedMapper {

    Tagged<Integer> map(Tagged<String> source);
}
// end::mapper[]
