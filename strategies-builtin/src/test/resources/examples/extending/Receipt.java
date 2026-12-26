package examples.extending;

public final class Receipt {
    public final Money total;
    public final String paid;
    public final Money fee;

    public Receipt(Money total, String paid, Money fee) {
        this.total = total;
        this.paid = paid;
        this.fee = fee;
    }
}
