package br.com.fincontrol.creditcard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreditCardChargeResponse(UUID id, UUID creditCardId, String description,
                                       BigDecimal amount, LocalDate chargedOn, LocalDate billedOn) {
    public static CreditCardChargeResponse from(CreditCardCharge charge) {
        return new CreditCardChargeResponse(charge.getId(), charge.getCreditCard().getId(),
                charge.getDescription(), charge.getAmount(), charge.getChargedOn(), charge.getBilledOn());
    }
}
