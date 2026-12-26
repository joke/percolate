package io.github.joke.percolate.spi.builtins;

import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SwitchStyle;
import java.util.Optional;
import javax.lang.model.SourceVersion;
import lombok.experimental.UtilityClass;

import static io.github.joke.percolate.spi.CompilerOption.oneOf;
import static io.github.joke.percolate.spi.SwitchStyle.AUTO;
import static java.lang.Integer.parseInt;
import static java.util.Locale.ROOT;

// The option percolate.switch.style and the source level, as each strategy that renders a switch reads them.
@UtilityClass
public class SwitchStyles {

    private static final String SWITCH_STYLE_OPTION = "percolate.switch.style";

    // What a strategy that reads the option declares.
    public static CompilerOption option() {
        return oneOf(SWITCH_STYLE_OPTION, "AUTO", "CLASSIC", "ARROW");
    }

    // The raw value of the option, which the strategy parses.
    public static Optional<String> configured(final ResolveCtx ctx) {
        return ctx.option(SWITCH_STYLE_OPTION);
    }

    // An absent switch.style is AUTO. The processor refuses a value that no strategy declares.
    public static SwitchStyle parse(final Optional<String> configured) {
        return configured.map(SwitchStyles::toStyle).orElse(AUTO);
    }

    public static SwitchStyle toStyle(final String raw) {
        try {
            return SwitchStyle.valueOf(raw.toUpperCase(ROOT));
        } catch (final IllegalArgumentException e) {
            return AUTO;
        }
    }

    // A number, because SourceVersion has no constant of a version above that of the running compiler. The number of
    // SourceVersion.RELEASE_n is the end of its name.
    public static int level(final SourceVersion sourceVersion) {
        return parseInt(sourceVersion.name().substring("RELEASE_".length()));
    }
}
