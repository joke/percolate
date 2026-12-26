package io.github.joke.percolate.processor;

import lombok.Value;

// The position of an error as names and numbers, so that it can be found again after a later round: the type, the
// signature of the method, the parameter, the annotation and its member. An element of a round cannot be kept.
@Value
class Location {

    // The index of a value that is not there.
    static final int NONE = -1;

    String type;
    String method;
    int parameter;
    int annotation;
    String member;

    // The index in the array of the member.
    int item;
}
