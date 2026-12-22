package io.github.joke.percolate.spi.builtins.usedtypes;

import io.github.joke.percolate.Ambient;

/** The handwritten used types. Each names itself in its result, so a test sees which one percolate called. */
public interface Used {

    class First {
        public Types.ItemView first(final Types.Item item) {
            return new Types.ItemView("first");
        }
    }

    class Second {
        public Types.ItemView second(final Types.Item item) {
            return new Types.ItemView("second");
        }
    }

    class Other {
        public Types.OtherItemView other(final Types.Item item) {
            return new Types.OtherItemView("other");
        }
    }

    class Tagged {
        public Types.ItemView tagged(final Types.Item item, @Ambient final String tag) {
            return new Types.ItemView(tag);
        }
    }

    abstract class Converter<S, T> {
        public abstract T convert(S source);
    }

    class InheritedConverter extends Converter<Types.Item, Types.ItemView> {
        @Override
        public Types.ItemView convert(final Types.Item source) {
            return new Types.ItemView("inherited");
        }
    }
}
