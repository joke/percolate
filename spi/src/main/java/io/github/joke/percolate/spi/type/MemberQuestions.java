package io.github.joke.percolate.spi.type;

import java.util.stream.Stream;

/** The questions about the members of a type. */
public interface MemberQuestions {

    /**
     * The members of {@code type} that the generated code can use, with the types of this use: its own and the
     * inherited ones, without those of {@code java.lang.Object}. A member is left out if the generated class cannot
     * access it or its class, or if it declares a checked exception. The constructors of a class that cannot be created
     * are left out, too. A type that is no class or interface has no members.
     */
    Stream<Member> members(TypeUse type);

    /**
     * Each member of {@code type}, also the ones that the generated code cannot use and the fields of its
     * superclasses that it does not inherit. It answers questions about the data that a class holds. Never write code
     * that uses such a member.
     */
    Stream<Member> everyMember(TypeUse type);
}
