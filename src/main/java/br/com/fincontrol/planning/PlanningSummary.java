package br.com.fincontrol.planning;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

public record PlanningSummary(
        YearMonth month,
        BigDecimal currentAccountBalance,
        BigDecimal plannedIncome,
        BigDecimal plannedExpenses,
        BigDecimal generalExpenses,
        BigDecimal cardBills,
        List<CardBillProjection> cardBillItems,
        BigDecimal projectedCreditExpenses,
        BigDecimal projectedFinalBalance,
        BigDecimal spendingTotal,
        BigDecimal spendingPercentage,
        SpendingAlert spendingAlert,
        BigDecimal amountUntilYellow,
        BigDecimal amountUntilRed,
        BigDecimal amountAboveRed
) { }
