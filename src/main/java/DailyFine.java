import java.math.BigDecimal;

public class DailyFine implements FineStrategy {

    @Override
    public BigDecimal calculate(long d, BigDecimal r) {
        return r.multiply(BigDecimal.valueOf(Math.max(0, d)));
    }
}