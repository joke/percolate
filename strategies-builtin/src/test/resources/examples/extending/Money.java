package examples.extending;

public final class Money {
    private final int amount;
    private final String currency;

    public Money(int amount, String currency) {
        this.amount = amount;
        this.currency = currency;
    }

    public static Money parse(String text) {
        String[] parts = text.split(" ");
        return new Money(Integer.parseInt(parts[0]), parts[1]);
    }

    public String format() {
        return amount + " " + currency;
    }
}
