package com.acme;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

// tag::library[]
// A class of a library: the mapper reads it from its class file.
@NullMarked
public final class Person {

    public @Nullable String getNickname() {
        return null;
    }
}
// end::library[]
