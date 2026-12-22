package io.github.joke.percolate.processor.declaration;

import java.util.List;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;

/** Permitted: the reader of the {@code @Mapper} declaration reads its annotation off an Element. */
public class DeclarationReadsRawAnnotation {
    public List<? extends AnnotationMirror> read(final Element element) {
        return element.getAnnotationMirrors();
    }
}
