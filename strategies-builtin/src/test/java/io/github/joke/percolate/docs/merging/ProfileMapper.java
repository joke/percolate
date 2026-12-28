package io.github.joke.percolate.docs.merging;

import io.github.joke.percolate.Ambient;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface ProfileMapper {

    @MapAll(source = "current")
    @Map(target = "nickname", source = "delta.nickname", using = "keep")
    Profile apply(@Ambient Profile current, ProfileDelta delta);

    default String keep(@Nullable String nickname, @Ambient Profile current) {
        return nickname == null ? current.getNickname() : nickname;
    }
}
// end::mapper[]

// tag::model[]
final class Profile {
    private final String login;
    private final String nickname;

    Profile(String login, String nickname) {
        this.login = login;
        this.nickname = nickname;
    }

    public String getLogin() {
        return login;
    }

    public String getNickname() {
        return nickname;
    }
}

final class ProfileDelta {
    private final @Nullable String nickname;

    ProfileDelta(@Nullable String nickname) {
        this.nickname = nickname;
    }

    public @Nullable String getNickname() {
        return nickname;
    }
}
// end::model[]
