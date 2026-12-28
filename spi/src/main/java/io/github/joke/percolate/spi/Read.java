package io.github.joke.percolate.spi;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;

import static io.github.joke.percolate.spi.Subjects.none;

/** One way to read a segment of a source path from its parent. */
@Value
@AllArgsConstructor
public class Read {

    String label;
    int weight;
    OperationCodegen codegen;
    TypeUse result;

    /** Where the member that is read is declared. It only places the text of an error. */
    @EqualsAndHashCode.Exclude
    Subject subject;

    public Read(final String label, final int weight, final OperationCodegen codegen, final TypeUse result) {
        this(label, weight, codegen, result, none());
    }

    /** This read with the declaration of the member. */
    public Read at(final Subject declaration) {
        return new Read(label, weight, codegen, result, declaration);
    }
}
