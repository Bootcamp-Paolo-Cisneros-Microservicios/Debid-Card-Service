package com.bootcamp.debit_card_service.service.impl;

import com.bootcamp.debit_card_service.dto.response.DebitCardBalanceResponse;
import com.bootcamp.debit_card_service.dto.request.DebitCardRequest;
import com.bootcamp.debit_card_service.event.publisher.DebitCardEventPublisher;
import com.bootcamp.debit_card_service.exception.custom.AccountNotFoundException;
import com.bootcamp.debit_card_service.exception.custom.BusinessLogicException;
import com.bootcamp.debit_card_service.exception.custom.DebitCardNotFoundException;
import com.bootcamp.debit_card_service.mapper.DebitCardMapper;
import com.bootcamp.debit_card_service.model.document.AccountSnapshot;
import com.bootcamp.debit_card_service.model.enums.AccountType;
import com.bootcamp.debit_card_service.model.document.CreditSnapshot;
import com.bootcamp.debit_card_service.model.document.DebitCard;
import com.bootcamp.debit_card_service.repository.AccountSnapshotRepository;
import com.bootcamp.debit_card_service.repository.CreditSnapshotRepository;
import com.bootcamp.debit_card_service.repository.DebitCardRepository;
import com.bootcamp.debit_card_service.util.CardNumberGenerator;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebitCardServiceImplTest {

    private static final String CUSTOMER_ID = "customer-1";
    private static final String OTHER_CUSTOMER_ID = "customer-2";
    private static final String MAIN_ACCOUNT_ID = "account-1";
    private static final String EXTRA_ACCOUNT_ID = "account-2";
    private static final String CARD_ID = "card-1";
    private static final String CARD_NUMBER = "4000123456789010";
    private static final String TAKEN_CARD_NUMBER = "4000999999999999";
    private static final BigDecimal ACCOUNT_BALANCE = new BigDecimal("250.00");

    @Mock
    private DebitCardRepository debitCardRepository;

    @Mock
    private AccountSnapshotRepository accountSnapshotRepository;

    @Mock
    private CreditSnapshotRepository creditSnapshotRepository;

    @Mock
    private CardNumberGenerator cardNumberGenerator;

    @Mock
    private DebitCardEventPublisher debitCardEventPublisher;

    @Spy
    private DebitCardMapper debitCardMapper = Mappers.getMapper(DebitCardMapper.class);

    @InjectMocks
    private DebitCardServiceImpl debitCardService;

    @Captor
    private ArgumentCaptor<DebitCard> debitCardCaptor;

    @Test
    void create_whenRequestIsValid_savesCardAndPublishesEvent() {
        when(creditSnapshotRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Flowable.just(
                credit(new BigDecimal("500.00"), LocalDate.now().plusDays(10)),
                credit(BigDecimal.ZERO, LocalDate.now().minusDays(10)),
                credit(null, LocalDate.now().minusDays(10)),
                credit(new BigDecimal("500.00"), null)));
        when(accountSnapshotRepository.findById(MAIN_ACCOUNT_ID))
                .thenReturn(Maybe.just(account(MAIN_ACCOUNT_ID, CUSTOMER_ID, AccountType.SAVINGS)));
        when(accountSnapshotRepository.findById(EXTRA_ACCOUNT_ID))
                .thenReturn(Maybe.just(account(EXTRA_ACCOUNT_ID, CUSTOMER_ID, AccountType.CHECKING)));
        when(cardNumberGenerator.generate()).thenReturn(CARD_NUMBER);
        when(debitCardRepository.existsByCardNumber(CARD_NUMBER)).thenReturn(Single.just(false));
        stubCardSave();
        when(debitCardEventPublisher.publishDebitCardCreated(any(DebitCard.class))).thenReturn(Completable.complete());

        debitCardService.create(new DebitCardRequest(CUSTOMER_ID, MAIN_ACCOUNT_ID, List.of(EXTRA_ACCOUNT_ID)))
                .test()
                .assertNoErrors()
                .assertValue(response -> CARD_ID.equals(response.id())
                        && CARD_NUMBER.equals(response.cardNumber())
                        && CUSTOMER_ID.equals(response.customerId())
                        && MAIN_ACCOUNT_ID.equals(response.mainAccountId())
                        && List.of(MAIN_ACCOUNT_ID, EXTRA_ACCOUNT_ID).equals(response.accountIds()));

        verify(debitCardRepository).save(debitCardCaptor.capture());
        DebitCard saved = debitCardCaptor.getValue();
        assertThat(saved.getCardNumber()).isEqualTo(CARD_NUMBER);
        assertThat(saved.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getMainAccountId()).isEqualTo(MAIN_ACCOUNT_ID);
        assertThat(saved.getAccountIds()).containsExactly(MAIN_ACCOUNT_ID, EXTRA_ACCOUNT_ID);
        assertThat(saved.getCreatedAt()).isNotNull();
        verify(debitCardEventPublisher).publishDebitCardCreated(saved);
    }

    @Test
    void create_whenGeneratedCardNumberAlreadyExists_retriesWithNewNumber() {
        when(creditSnapshotRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Flowable.empty());
        when(accountSnapshotRepository.findById(MAIN_ACCOUNT_ID))
                .thenReturn(Maybe.just(account(MAIN_ACCOUNT_ID, CUSTOMER_ID, AccountType.SAVINGS)));
        when(cardNumberGenerator.generate()).thenReturn(TAKEN_CARD_NUMBER, CARD_NUMBER);
        when(debitCardRepository.existsByCardNumber(TAKEN_CARD_NUMBER)).thenReturn(Single.just(true));
        when(debitCardRepository.existsByCardNumber(CARD_NUMBER)).thenReturn(Single.just(false));
        stubCardSave();
        when(debitCardEventPublisher.publishDebitCardCreated(any(DebitCard.class))).thenReturn(Completable.complete());

        debitCardService.create(new DebitCardRequest(CUSTOMER_ID, MAIN_ACCOUNT_ID, null))
                .test()
                .assertNoErrors()
                .assertValue(response -> CARD_NUMBER.equals(response.cardNumber())
                        && List.of(MAIN_ACCOUNT_ID).equals(response.accountIds()));

        verify(cardNumberGenerator, times(2)).generate();
        verify(debitCardRepository).save(debitCardCaptor.capture());
        assertThat(debitCardCaptor.getValue().getCardNumber()).isEqualTo(CARD_NUMBER);
    }

    @Test
    void create_whenCustomerHasOverdueDebt_failsWithBusinessError() {
        when(creditSnapshotRepository.findByCustomerId(CUSTOMER_ID))
                .thenReturn(Flowable.just(credit(new BigDecimal("150.00"), LocalDate.now().minusDays(1))));

        debitCardService.create(new DebitCardRequest(CUSTOMER_ID, MAIN_ACCOUNT_ID, List.of()))
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> "Customer has overdue debt".equals(error.getMessage()));

        verifyNoInteractions(accountSnapshotRepository, cardNumberGenerator, debitCardRepository,
                debitCardEventPublisher);
    }

    @Test
    void create_whenAccountIsLinkedTwice_failsWithBusinessError() {
        when(creditSnapshotRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Flowable.empty());

        debitCardService.create(new DebitCardRequest(CUSTOMER_ID, MAIN_ACCOUNT_ID, List.of(MAIN_ACCOUNT_ID)))
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> "An account cannot be linked twice to the same card".equals(error.getMessage()));

        verifyNoInteractions(accountSnapshotRepository, cardNumberGenerator, debitCardRepository,
                debitCardEventPublisher);
    }

    @Test
    void create_whenAdditionalAccountDoesNotExist_failsWithBusinessError() {
        when(creditSnapshotRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Flowable.empty());
        when(accountSnapshotRepository.findById(MAIN_ACCOUNT_ID))
                .thenReturn(Maybe.just(account(MAIN_ACCOUNT_ID, CUSTOMER_ID, AccountType.SAVINGS)));
        when(accountSnapshotRepository.findById(EXTRA_ACCOUNT_ID)).thenReturn(Maybe.empty());

        debitCardService.create(new DebitCardRequest(CUSTOMER_ID, MAIN_ACCOUNT_ID, List.of(EXTRA_ACCOUNT_ID)))
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> ("Account not found: " + EXTRA_ACCOUNT_ID).equals(error.getMessage()));

        verifyNoInteractions(cardNumberGenerator, debitCardRepository, debitCardEventPublisher);
    }

    @Test
    void create_whenAccountBelongsToAnotherCustomer_failsWithBusinessError() {
        when(creditSnapshotRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Flowable.empty());
        when(accountSnapshotRepository.findById(MAIN_ACCOUNT_ID))
                .thenReturn(Maybe.just(account(MAIN_ACCOUNT_ID, OTHER_CUSTOMER_ID, AccountType.SAVINGS)));

        debitCardService.create(new DebitCardRequest(CUSTOMER_ID, MAIN_ACCOUNT_ID, List.of()))
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> ("Account " + MAIN_ACCOUNT_ID + " does not belong to customer " + CUSTOMER_ID)
                        .equals(error.getMessage()));

        verifyNoInteractions(cardNumberGenerator, debitCardRepository, debitCardEventPublisher);
    }

    @Test
    void create_whenAccountIsFixedTerm_failsWithBusinessError() {
        when(creditSnapshotRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Flowable.empty());
        when(accountSnapshotRepository.findById(MAIN_ACCOUNT_ID))
                .thenReturn(Maybe.just(account(MAIN_ACCOUNT_ID, CUSTOMER_ID, AccountType.FIXED_TERM)));

        debitCardService.create(new DebitCardRequest(CUSTOMER_ID, MAIN_ACCOUNT_ID, List.of()))
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> "Only savings and checking accounts can be linked to a debit card"
                        .equals(error.getMessage()));

        verifyNoInteractions(cardNumberGenerator, debitCardRepository, debitCardEventPublisher);
    }

    @Test
    void findById_whenCardExists_returnsCard() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.just(debitCard()));

        debitCardService.findById(CARD_ID)
                .test()
                .assertValue(response -> CARD_ID.equals(response.id())
                        && CARD_NUMBER.equals(response.cardNumber())
                        && List.of(MAIN_ACCOUNT_ID, EXTRA_ACCOUNT_ID).equals(response.accountIds()));
    }

    @Test
    void findById_whenCardDoesNotExist_failsWithNotFound() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.empty());

        debitCardService.findById(CARD_ID)
                .test()
                .assertError(DebitCardNotFoundException.class)
                .assertError(error -> ("Debit card not found with id: " + CARD_ID).equals(error.getMessage()));
    }

    @Test
    void findByCustomerId_returnsAllCardsOfCustomer() {
        DebitCard otherCard = debitCard();
        otherCard.setId("card-2");
        when(debitCardRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Flowable.just(debitCard(), otherCard));

        debitCardService.findByCustomerId(CUSTOMER_ID)
                .test()
                .assertValueCount(2)
                .assertValueAt(0, response -> CARD_ID.equals(response.id()))
                .assertValueAt(1, response -> "card-2".equals(response.id()))
                .assertComplete();
    }

    @Test
    void getBalance_whenMainAccountExists_returnsMainAccountBalance() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.just(debitCard()));
        when(accountSnapshotRepository.findById(MAIN_ACCOUNT_ID))
                .thenReturn(Maybe.just(account(MAIN_ACCOUNT_ID, CUSTOMER_ID, AccountType.SAVINGS)));

        debitCardService.getBalance(CARD_ID)
                .test()
                .assertValue(new DebitCardBalanceResponse(
                        CARD_ID, CARD_NUMBER, MAIN_ACCOUNT_ID, "number-" + MAIN_ACCOUNT_ID, ACCOUNT_BALANCE));
    }

    @Test
    void getBalance_whenCardDoesNotExist_failsWithNotFound() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.empty());

        debitCardService.getBalance(CARD_ID)
                .test()
                .assertError(DebitCardNotFoundException.class);

        verifyNoInteractions(accountSnapshotRepository);
    }

    @Test
    void getBalance_whenMainAccountSnapshotIsMissing_failsWithAccountNotFound() {
        when(debitCardRepository.findById(CARD_ID)).thenReturn(Maybe.just(debitCard()));
        when(accountSnapshotRepository.findById(MAIN_ACCOUNT_ID)).thenReturn(Maybe.empty());

        debitCardService.getBalance(CARD_ID)
                .test()
                .assertError(AccountNotFoundException.class)
                .assertError(error -> ("Account not found: " + MAIN_ACCOUNT_ID).equals(error.getMessage()));
    }

    private void stubCardSave() {
        when(debitCardRepository.save(any(DebitCard.class))).thenAnswer(invocation -> {
            DebitCard debitCard = invocation.getArgument(0);
            debitCard.setId(CARD_ID);
            return Single.just(debitCard);
        });
    }

    private static DebitCard debitCard() {
        return DebitCard.builder()
                .id(CARD_ID)
                .cardNumber(CARD_NUMBER)
                .customerId(CUSTOMER_ID)
                .mainAccountId(MAIN_ACCOUNT_ID)
                .accountIds(List.of(MAIN_ACCOUNT_ID, EXTRA_ACCOUNT_ID))
                .createdAt(LocalDateTime.now())
                .build();
    }

    private static AccountSnapshot account(String accountId, String customerId, AccountType accountType) {
        return AccountSnapshot.builder()
                .accountId(accountId)
                .accountNumber("number-" + accountId)
                .customerId(customerId)
                .accountType(accountType)
                .balance(ACCOUNT_BALANCE)
                .build();
    }

    private static CreditSnapshot credit(BigDecimal outstandingBalance, LocalDate dueDate) {
        return CreditSnapshot.builder()
                .creditId("credit-1")
                .customerId(CUSTOMER_ID)
                .outstandingBalance(outstandingBalance)
                .dueDate(dueDate)
                .build();
    }
}
