package br.com.fincontrol.creditcard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** installmentNumber/totalInstallments are null for single purchases; projected marks an inferred installment. */
public record CreditCardChargeResponse(UUID id, UUID creditCardId, String description,
                                       BigDecimal amount, LocalDate chargedOn, LocalDate billedOn,
                                       Integer installmentNumber, Integer totalInstallments, boolean projected,
                                       boolean manual, boolean series, boolean excluded) {
    public static CreditCardChargeResponse from(CreditCardCharge charge) {
        return new CreditCardChargeResponse(charge.getId(), charge.getCreditCard().getId(),
                charge.getDescription(), charge.getAmount(), charge.getChargedOn(), charge.getBilledOn(),
                charge.getInstallmentNumber(), charge.getTotalInstallments(), charge.isProjected(),
                charge.isManual(), charge.getSeriesId() != null, charge.isExcluded());
    }
}
