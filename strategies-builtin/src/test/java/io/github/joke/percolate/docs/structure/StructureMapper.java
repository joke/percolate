package io.github.joke.percolate.docs.structure;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface StructureMapper {

    default Label label(Code code) {
        return new Label(code.getValue());
    }

    // The declaration names the parts of the target, so percolate builds it.
    @Map(target = "first", source = "shelf.codes")
    @Map(target = "all", source = "shelf.nested")
    Summary summary(Shelf shelf);

    // The same type: the value is used, and a list is copied.
    List<String> names(List<String> names);

    // A method for exactly this pair: the property "first" of the summary calls it.
    default Label first(List<Code> codes) {
        return label(codes.get(0));
    }

    // The source can be absent: the present value is mapped, and null gives an empty Optional.
    Optional<Label> maybe(@Nullable Code code);

    // A supertype of the source: the value is used.
    Object any(Code code);

    // A method that accepts the source, as in Java: label(Code) takes an Isbn.
    Label isbn(Isbn isbn);

    // Two sequences: one element for each element.
    Set<Label> labels(Set<Code> codes);

    // A container for one value: the value is wrapped.
    List<Label> listOfOne(Code code);

    // A sequence never becomes one value, and percolate never flattens. A method of your own does it. The property
    // "all" of the summary calls this one.
    default Set<Label> flatten(List<List<Code>> nested) {
        return nested.stream().flatMap(List::stream).map(this::label).collect(Collectors.toSet());
    }

    // Two plain values: the cheapest chain of conversions.
    Long count(Integer count);
}
// end::mapper[]

// tag::model[]
class Code {
    private final String value;

    Code(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}

final class Isbn extends Code {
    Isbn(String value) {
        super(value);
    }
}

final class Label {
    private final String text;

    Label(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }
}

final class Shelf {
    private final List<Code> codes;
    private final List<List<Code>> nested;

    Shelf(List<Code> codes, List<List<Code>> nested) {
        this.codes = codes;
        this.nested = nested;
    }

    public List<Code> getCodes() {
        return codes;
    }

    public List<List<Code>> getNested() {
        return nested;
    }
}

final class Summary {
    private final Label first;
    private final Set<Label> all;

    Summary(Label first, Set<Label> all) {
        this.first = first;
        this.all = all;
    }

    public Label getFirst() {
        return first;
    }

    public Set<Label> getAll() {
        return all;
    }
}
// end::model[]
