package io.github.joke.percolate.processor;

import lombok.Value;

/**
 * The name of a mapper, which stays valid across rounds. Two modules of one compilation can each have a type with the
 * same qualified name, so the module is a part of the name. It is empty without a named module.
 */
@Value
class MapperName {
    String module;
    String type;
}
