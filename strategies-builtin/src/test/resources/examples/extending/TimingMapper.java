// tag::mapper[]
package examples.extending;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

@Mapper
public interface TimingMapper {

    @Map(target = "seconds", source = "timer.timeout")
    Timing map(Timer timer);
}
// end::mapper[]
