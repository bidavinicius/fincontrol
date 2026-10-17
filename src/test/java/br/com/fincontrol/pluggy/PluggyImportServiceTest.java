package br.com.fincontrol.pluggy;

import br.com.fincontrol.account.*;
import br.com.fincontrol.investment.*;
import br.com.fincontrol.transaction.*;
import br.com.fincontrol.category.*;
import br.com.fincontrol.creditcard.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PluggyImportServiceTest {
    @Test void shouldUpsertWithoutDoublingBalanceOrRecreatingPositions() {
        AccountRepository accounts=mock(AccountRepository.class);
        InvestmentRepository investments=mock(InvestmentRepository.class);
        FinancialTransactionRepository transactions=mock(FinancialTransactionRepository.class);
        Map<String,Account> accountStore=new HashMap<>();
        Map<String,Investment> investmentStore=new HashMap<>();
        Map<String,FinancialTransaction> transactionStore=new HashMap<>();
        when(accounts.findBySourceAndExternalId(eq("PLUGGY"),anyString())).thenAnswer(i->Optional.ofNullable(accountStore.get(i.getArgument(1))));
        when(accounts.save(any())).thenAnswer(i->{Account a=i.getArgument(0);accountStore.put("account",a);return a;});
        when(investments.findBySourceAndExternalId(eq("PLUGGY"),anyString())).thenAnswer(i->Optional.ofNullable(investmentStore.get(i.getArgument(1))));
        when(investments.save(any())).thenAnswer(i->{Investment p=i.getArgument(0);investmentStore.put(p.getExternalId(),p);return p;});
        when(transactions.findBySourceAndExternalId(eq(TransactionSource.PLUGGY),anyString())).thenAnswer(i->Optional.ofNullable(transactionStore.get(i.getArgument(1))));
        when(transactions.save(any())).thenAnswer(i->{FinancialTransaction t=i.getArgument(0);transactionStore.put(t.getExternalId(),t);return t;});
        CategoryRuleService rules=mock(CategoryRuleService.class);
        Category food=new Category("Alimentação",CategoryType.EXPENSE,"#123456");
        when(rules.rulesForMatching()).thenReturn(List.of(new CategoryRule("mercado",food)));
        PluggyImportService service=new PluggyImportService(accounts,transactions,investments,
                mock(CreditCardRepository.class),mock(CreditCardChargeRepository.class),
                mock(CreditCardBillRepository.class),rules);
        LocalDate date=LocalDate.now();
        var movement=new PluggySnapshot.Movement("transaction","Mercado",new BigDecimal("149.90"),TransactionType.EXPENSE,date);
        var bank=new PluggySnapshot.BankAccount("account","Conta","Meu Pluggy",AccountType.CHECKING,new BigDecimal("850.10"),List.of(movement));
        var position=new PluggySnapshot.Position("investment","item",new InvestmentRequest("CDB","","Meu Pluggy",InvestmentType.FIXED_INCOME,BigDecimal.ONE,null,new BigDecimal("1100"),date));
        var snapshot=new PluggySnapshot(List.of(bank),List.of(),List.of(position),List.of("item"),List.of(),date.minusMonths(12));
        service.apply(snapshot);
        assertEquals(food,transactionStore.get("transaction").getCategory());
        Category manualCategory=new Category("Minha escolha",CategoryType.EXPENSE,"#123456");
        transactionStore.get("transaction").categorize(manualCategory);
        UUID original=accountStore.get("account").getId();
        service.apply(snapshot);
        assertEquals(manualCategory,transactionStore.get("transaction").getCategory());
        Category incomeCategory=new Category("Crédito validado",CategoryType.INCOME,"#228866");
        transactionStore.get("transaction").adjustImportedClassification(
                TransactionType.INCOME,incomeCategory,PaymentMethod.NONE,null);
        service.apply(snapshot);
        assertEquals(TransactionType.INCOME,transactionStore.get("transaction").getType());
        assertEquals(incomeCategory,transactionStore.get("transaction").getCategory());

        var planned=new FinancialTransaction(accountStore.get("account"),food,"Mercado mensal",
                new BigDecimal("149.90"),TransactionType.EXPENSE,date,TransactionSource.MANUAL,null);
        planned.configurePlanning(true,TransactionRecurrence.MONTHLY,date.plusYears(1),PaymentMethod.CREDIT,null);
        transactionStore.get("transaction").adjustImportedClassification(
                TransactionType.EXPENSE,food,PaymentMethod.CREDIT,planned);
        when(transactions.findFirstByScheduledTrueAndTypeAndAutoMatchDescriptionAndAutoMatchAmount(
                TransactionType.EXPENSE,"MERCADO",new BigDecimal("149.90"))).thenReturn(Optional.of(planned));
        var nextMovement=new PluggySnapshot.Movement("transaction-next","Mercado",new BigDecimal("149.90"),
                TransactionType.EXPENSE,date.plusMonths(1));
        var nextBank=new PluggySnapshot.BankAccount("account","Conta","Meu Pluggy",AccountType.CHECKING,
                new BigDecimal("850.10"),List.of(movement,nextMovement));
        service.apply(new PluggySnapshot(List.of(nextBank),List.of(),List.of(position),List.of("item"),List.of(),date.minusMonths(12)));
        assertEquals(PaymentMethod.CREDIT,transactionStore.get("transaction-next").getPaymentMethod());
        assertEquals(planned,transactionStore.get("transaction-next").getMatchedScheduledTransaction());
        assertEquals(1,accountStore.size());assertEquals(1,investmentStore.size());assertEquals(2,transactionStore.size());
        assertEquals(original,accountStore.get("account").getId());
        when(accounts.findAll()).thenReturn(List.copyOf(accountStore.values()));
        AccountResponse response=new AccountService(accounts,transactions).list().get(0);
        assertEquals(new BigDecimal("850.10"),response.currentBalance());
        assertNull(response.openingBalance());
        verify(transactions,never()).calculateTransactionBalance(any());
    }

    @Test void shouldOnlyReconcileRowsFromCompleteProviderWindows() {
        AccountRepository accounts=mock(AccountRepository.class);
        InvestmentRepository investments=mock(InvestmentRepository.class);
        FinancialTransactionRepository transactions=mock(FinancialTransactionRepository.class);
        Account account=new Account("Conta","Banco",AccountType.CHECKING,BigDecimal.ZERO);
        account.markImported("account");
        LocalDate start=LocalDate.now().minusMonths(12);
        FinancialTransaction obsolete=new FinancialTransaction(account,null,"Obsoleta",BigDecimal.ONE,TransactionType.EXPENSE,start,TransactionSource.PLUGGY,"obsolete");
        when(accounts.findBySourceAndExternalId("PLUGGY","account")).thenReturn(Optional.of(account));
        when(transactions.findByAccountIdAndSourceAndOccurredOnGreaterThanEqual(account.getId(),TransactionSource.PLUGGY,start)).thenReturn(List.of(obsolete));
        var bank=new PluggySnapshot.BankAccount("account","Conta","Banco",AccountType.CHECKING,BigDecimal.ZERO,List.of());
        var result=new PluggyImportService(accounts,transactions,investments,mock(CreditCardRepository.class),
                mock(CreditCardChargeRepository.class),mock(CreditCardBillRepository.class),mock(CategoryRuleService.class))
                .apply(new PluggySnapshot(List.of(bank),List.of(),List.of(),List.of(),List.of(),start));
        verify(transactions).delete(obsolete);
        verify(investments,never()).delete(any());
        assertEquals(1,result.removed());
    }

    @Test void shouldUpsertPluggyCardsAndChargesWithoutDuplicates() {
        CreditCardRepository cards=mock(CreditCardRepository.class);
        CreditCardChargeRepository charges=mock(CreditCardChargeRepository.class);
        Map<String,CreditCard> cardStore=new HashMap<>();
        Map<String,CreditCardCharge> chargeStore=new HashMap<>();
        when(cards.findBySourceAndExternalId("PLUGGY","card")).thenAnswer(i->Optional.ofNullable(cardStore.get("card")));
        when(cards.save(any())).thenAnswer(i->{CreditCard card=i.getArgument(0);cardStore.put(card.getExternalId(),card);return card;});
        when(charges.findBySourceAndExternalId("PLUGGY","charge")).thenAnswer(i->Optional.ofNullable(chargeStore.get("charge")));
        when(charges.save(any())).thenAnswer(i->{CreditCardCharge charge=i.getArgument(0);chargeStore.put(charge.getExternalId(),charge);return charge;});
        when(charges.findByCreditCardIdAndSourceAndBilledOnGreaterThanEqual(any(),eq("PLUGGY"),any()))
                .thenAnswer(i->List.copyOf(chargeStore.values()));
        LocalDate today=LocalDate.now();
        var purchase=new PluggySnapshot.CardCharge("charge","Mercado",new BigDecimal("89.90"),today,today.withDayOfMonth(1));
        var card=new PluggySnapshot.CreditCardData("card","item","Mastercard","Banco",
                new BigDecimal("5000"),new BigDecimal("420.50"),new BigDecimal("4579.50"),List.of(purchase),List.of());
        var snapshot=new PluggySnapshot(List.of(),List.of(card),List.of(),List.of(),List.of(),today.minusMonths(12));
        PluggyImportService service=new PluggyImportService(mock(AccountRepository.class),
                mock(FinancialTransactionRepository.class),mock(InvestmentRepository.class),cards,charges,
                mock(CreditCardBillRepository.class),mock(CategoryRuleService.class));

        service.apply(snapshot);
        service.apply(snapshot);

        assertEquals(1,cardStore.size());
        assertEquals(1,chargeStore.size());
        assertEquals("PLUGGY",cardStore.get("card").getSource());
        assertEquals(new BigDecimal("420.50"),cardStore.get("card").getCurrentBill());
    }
}
