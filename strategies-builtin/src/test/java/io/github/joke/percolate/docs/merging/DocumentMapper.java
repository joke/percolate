package io.github.joke.percolate.docs.merging;

import io.github.joke.percolate.Ignore;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.Mapper;

// tag::mapper[]
@Mapper
public interface DocumentMapper {

    @MapAll(source = "patch", over = "current")
    @Map(target = "version", source = "current.version")
    @Ignore(source = "patch.version")
    Document apply(Document current, DocumentPatch patch);
}
// end::mapper[]

// tag::model[]
final class Document {
    private final String id;
    private final long version;
    private final String title;

    Document(String id, long version, String title) {
        this.id = id;
        this.version = version;
        this.title = title;
    }

    public String getId() {
        return id;
    }

    public long getVersion() {
        return version;
    }

    public String getTitle() {
        return title;
    }
}

final class DocumentPatch {
    private final long version;
    private final String title;

    DocumentPatch(long version, String title) {
        this.version = version;
        this.title = title;
    }

    public long getVersion() {
        return version;
    }

    public String getTitle() {
        return title;
    }
}
// end::model[]
