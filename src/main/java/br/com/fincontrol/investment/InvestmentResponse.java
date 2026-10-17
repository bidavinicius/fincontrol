package br.com.fincontrol.investment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InvestmentResponse(UUID id, String name, String code, String institution, InvestmentType type,
        BigDecimal quantity, BigDecimal investedAmount, BigDecimal currentValue, BigDecimal gain,
        BigDecimal returnPercentage, LocalDate referenceDate, String source, Instant syncedAt) {

    public static InvestmentResponse from(Investment investment) {
        BigDecimal cost = investment.getInvestedAmount();
        BigDecimal gain = cost == null ? null : investment.getCurrentValue().subtract(cost);
        BigDecimal percentage = cost == null || cost.signum() == 0 ? null
                : gain.multiply(BigDecimal.valueOf(100)).divide(cost, 2, RoundingMode.HALF_UP);
        return new InvestmentResponse(investment.getId(), investment.getName(), investment.getCode(),
                investment.getInstitution(), investment.getType(), investment.getQuantity(), cost,
                investment.getCurrentValue(), gain, percentage, investment.getReferenceDate(),
                investment.getSource(), investment.getSyncedAt());
    }
}
