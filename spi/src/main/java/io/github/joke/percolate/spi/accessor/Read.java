package io.github.joke.percolate.spi.accessor;

import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.Value;
import lombok.With;

import static io.github.joke.percolate.spi.Subjects.none;
import static lombok.AccessLevel.PRIVATE;

/**
 * One way to read a segment of a source path from its parent. {@link #of} makes the read of a member, such as a getter
 * or a field, and {@link #withoutMember} a read that has none. {@link #withResult} gives the same read with a different
 * result, such as for code that gives a different value than the member.
 */
@Value
@AllArgsConstructor(access = PRIVATE)
public class Read {

    String label;
    int weight;
    Codegen codegen;

    @With
    TypeUse result;

    /**
     * The member that the code reads. percolate compares the segments of source paths by it, finds the data of a source
     * with it, and places the text of an error at its declaration.
     */
    Optional<Member> member;

    /** The read of {@code member}, which gives the type of the member. */
    public static Read of(final Member member, final String label, final int weight, final Codegen codegen) {
        return new Read(label, weight, codegen, member.getType(), Optional.of(member));
    }

    /** A read without a member, such as {@code node.get("x")}, where one method reads many properties. */
    public static Read withoutMember(
            final String label, final int weight, final Codegen codegen, final TypeUse result) {
        return new Read(label, weight, codegen, result, Optional.empty());
    }

    /** Where the member is declared. It only places the text of an error. */
    public Subject getSubject() {
        return member.map(found -> Subjects.of(found.getElement(), null, null)).orElse(none());
    }
}
