package io.github.joke.percolate.spi.builtins.usedtypes;

/** The beans of the used-type end-to-end mappers. */
public interface Types {

    final class Item {
        public String getSku() {
            return "sku";
        }
    }

    class ItemView {
        private final String origin;

        ItemView(final String origin) {
            this.origin = origin;
        }

        public String getOrigin() {
            return origin;
        }
    }

    final class DetailedItemView extends ItemView {
        DetailedItemView(final String origin) {
            super(origin);
        }
    }

    final class OtherItemView extends ItemView {
        OtherItemView(final String origin) {
            super(origin);
        }
    }

    final class Cart {
        public Item getItem() {
            return new Item();
        }
    }

    final class CartView {
        private final ItemView item;

        CartView(final ItemView item) {
            this.item = item;
        }

        public ItemView getItem() {
            return item;
        }
    }
}
