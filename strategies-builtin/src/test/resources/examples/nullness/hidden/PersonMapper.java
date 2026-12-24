package examples.nullness;

import com.acme.Person;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@NullMarked
@Mapper
public interface PersonMapper {

    @Map(target = "nickname", source = "person.nickname")
    Contact map(Person person);

    final class Contact {
        public Contact(@Nullable String nickname) {}
    }
}
// end::mapper[]
