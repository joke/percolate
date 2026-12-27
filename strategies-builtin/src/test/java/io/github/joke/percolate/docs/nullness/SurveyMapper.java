package io.github.joke.percolate.docs.nullness;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

// tag::mapper[]
@Mapper
public interface SurveyMapper {

    @Map(target = "scores", source = "survey.answers")
    @Map(target = "comments", source = "survey.comments")
    @Map(target = "rooms", source = "survey.rooms")
    SurveyResult map(Survey survey);

    default Score toScore(Answer answer) {
        return new Score(answer.points * 10);
    }

    // List<@Nullable String> to List<String>: the author decides that a null comment disappears.
    default List<String> written(List<@Nullable String> comments) {
        return comments.stream().filter(Objects::nonNull).collect(Collectors.toList());
    }

    // Map<String, @Nullable String> to Map<String, String>: the author decides what a null room becomes.
    default java.util.Map<String, String> known(java.util.Map<String, @Nullable String> rooms) {
        return rooms.entrySet().stream()
                .collect(Collectors.toMap(
                        java.util.Map.Entry::getKey, entry -> Objects.requireNonNullElse(entry.getValue(), "unknown")));
    }
}
// end::mapper[]

// tag::model[]
final class Survey {
    private final List<@Nullable Answer> answers;
    private final List<@Nullable String> comments;
    private final java.util.Map<String, @Nullable String> rooms;

    Survey(
            List<@Nullable Answer> answers,
            List<@Nullable String> comments,
            java.util.Map<String, @Nullable String> rooms) {
        this.answers = answers;
        this.comments = comments;
        this.rooms = rooms;
    }

    public List<@Nullable Answer> getAnswers() {
        return answers;
    }

    public List<@Nullable String> getComments() {
        return comments;
    }

    public java.util.Map<String, @Nullable String> getRooms() {
        return rooms;
    }
}

final class SurveyResult {
    private final List<@Nullable Score> scores;
    private final List<String> comments;
    private final java.util.Map<String, String> rooms;

    SurveyResult(List<@Nullable Score> scores, List<String> comments, java.util.Map<String, String> rooms) {
        this.scores = scores;
        this.comments = comments;
        this.rooms = rooms;
    }

    public List<@Nullable Score> getScores() {
        return scores;
    }

    public List<String> getComments() {
        return comments;
    }

    public java.util.Map<String, String> getRooms() {
        return rooms;
    }
}
// end::model[]

final class Answer {
    final int points;

    Answer(int points) {
        this.points = points;
    }
}

final class Score {
    final int value;

    Score(int value) {
        this.value = value;
    }
}
