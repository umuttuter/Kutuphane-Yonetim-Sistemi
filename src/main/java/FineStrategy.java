import java.math.BigDecimal;

public interface FineStrategy {

    BigDecimal calculate(long days, BigDecimal rate);
}