package io.github.joke.percolate.processor.lombok;

import java.util.List;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;

/** Permitted: the detection of Lombok reads the annotations off an Element to look for those of Lombok. */
public class LombokReadsRawAnnotation {
    public List<? extends AnnotationMirror> read(final Element element) {
        return element.getAnnotationMirrors();
    }
}
