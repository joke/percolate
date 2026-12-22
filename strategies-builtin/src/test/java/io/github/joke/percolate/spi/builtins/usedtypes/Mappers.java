package io.github.joke.percolate.spi.builtins.usedtypes;

import io.github.joke.percolate.Ambient;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;
import java.util.List;

interface CartBase<S, T> {
    @Map(target = "item", source = "source.item")
    T map(S source);
}

@Mapper(uses = Used.First.class)
interface GenericCartMapper extends CartBase<Types.Cart, Types.CartView> {}

/* A used mapper that has a used type of its own. */
@Mapper(uses = GenericCartMapper.class)
interface NestedCartMapper {
    List<Types.CartView> mapAll(List<Types.Cart> carts);
}

@Mapper(uses = Used.First.class)
interface ItemListMapper {
    List<Types.ItemView> map(List<Types.Item> items);
}

@Mapper(uses = Used.Tagged.class)
interface TaggedMapper {
    @Map(target = "item", source = "cart.item")
    Types.CartView map(Types.Cart cart, @Ambient String tag);
}

@Mapper(uses = Used.InheritedConverter.class)
interface InheritedMapper extends CartBase<Types.Cart, Types.CartView> {}

@Mapper(uses = Used.First.class)
interface OwnFirstMapper extends CartBase<Types.Cart, Types.CartView> {
    default Types.ItemView own(final Types.Item item) {
        return new Types.ItemView("own");
    }
}

@Mapper(uses = {Used.Second.class, Used.First.class})
interface OrderOfUsesMapper extends CartBase<Types.Cart, Types.CartView> {}

/* The mapper's own method returns a subclass, so the used method with the declared type is closer. */
@Mapper(uses = Used.First.class)
interface CloserReturnMapper extends CartBase<Types.Cart, Types.CartView> {
    default Types.DetailedItemView own(final Types.Item item) {
        return new Types.DetailedItemView("own");
    }
}

/* Equal costs: two return types, each one subclass step from the target. */
@Mapper(uses = Used.Other.class)
interface EqualCostMapper extends CartBase<Types.Cart, Types.CartView> {
    default Types.DetailedItemView own(final Types.Item item) {
        return new Types.DetailedItemView("own");
    }
}
