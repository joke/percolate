package io.github.joke.percolate.docs.migration;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface AccountMapper {

    @Map(target = "owner", source = "form.owner")
    @Map(target = "phone", source = "form.phone")
    @Map(target = "emails", source = "form.emails")
    @Map(target = "groups", source = "form.groupIds")
    Account map(AccountForm form);

    // A @Nullable String for a non-null target: requireNonNull before 2.0.0.
    default String required(@Nullable String value) {
        return Objects.requireNonNull(value, "a value is missing");
    }

    // An Optional for a non-null target: orElseThrow before 2.0.0.
    default Phone present(Optional<Phone> phone) {
        return phone.orElseThrow();
    }

    // Empty elements: left out before 2.0.0.
    default List<Email> presentEmails(List<Optional<Email>> emails) {
        return emails.stream().flatMap(Optional::stream).collect(Collectors.toList());
    }

    // Elements with a null result: left out before 2.0.0.
    default List<Group> knownGroups(List<Integer> ids) {
        return ids.stream().map(this::findGroup).filter(Objects::nonNull).collect(Collectors.toList());
    }

    default @Nullable Group findGroup(Integer id) {
        return id > 0 ? new Group(id) : null;
    }
}
// end::mapper[]

// tag::model[]
final class Phone {}

final class Email {}

final class Group {
    final int id;

    Group(int id) {
        this.id = id;
    }
}

final class AccountForm {
    private final @Nullable String owner;
    private final Optional<Phone> phone;
    private final List<Optional<Email>> emails;
    private final List<Integer> groupIds;

    AccountForm(@Nullable String owner, Optional<Phone> phone, List<Optional<Email>> emails, List<Integer> groupIds) {
        this.owner = owner;
        this.phone = phone;
        this.emails = emails;
        this.groupIds = groupIds;
    }

    public @Nullable String getOwner() {
        return owner;
    }

    public Optional<Phone> getPhone() {
        return phone;
    }

    public List<Optional<Email>> getEmails() {
        return emails;
    }

    public List<Integer> getGroupIds() {
        return groupIds;
    }
}

final class Account {
    final String owner;
    final Phone phone;
    final List<Email> emails;
    final List<Group> groups;

    Account(String owner, Phone phone, List<Email> emails, List<Group> groups) {
        this.owner = owner;
        this.phone = phone;
        this.emails = emails;
        this.groups = groups;
    }
}
// end::model[]
