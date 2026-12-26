package examples.extending;

public final class Order {
    public final String total;
    public final Money paid;

    public Order(String total, Money paid) {
        this.total = total;
        this.paid = paid;
    }
}
