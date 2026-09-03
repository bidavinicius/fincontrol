package br.com.fincontrol.transaction;

import br.com.fincontrol.account.Account;
import br.com.fincontrol.account.AccountType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FinancialTransactionTest {

    private final Account account = new Account(
            "Conta principal", "Banco de teste", AccountType.CHECKING, BigDecimal.ZERO
    );

    @Test
    void shouldCreateTransactionWithPositiveAmount() {
        FinancialTransaction transaction = new FinancialTransaction(
                account, null, "Salário", new BigDecimal("2300.00"), TransactionType.INCOME,
                LocalDate.of(2026, 9, 1), TransactionSource.MANUAL, null
        );

        assertEquals(new BigDecimal("2300.00"), transaction.getAmount());
        assertEquals(TransactionType.INCOME, transaction.getType());
    }

    @Test
    void shouldRejectZeroAmount() {
        assertThrows(IllegalArgumentException.class, () -> new FinancialTransaction(
                account, null, "Inválida", BigDecimal.ZERO, TransactionType.EXPENSE,
                LocalDate.of(2026, 9, 1), TransactionSource.MANUAL, null
        ));
    }
}
