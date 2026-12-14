package com.bootcamp.debit_card_service.service.impl;

import com.bootcamp.debit_card_service.dto.request.DebitCardRequest;
import com.bootcamp.debit_card_service.dto.response.DebitCardBalanceResponse;
import com.bootcamp.debit_card_service.dto.response.DebitCardResponse;
import com.bootcamp.debit_card_service.event.publisher.DebitCardEventPublisher;
import com.bootcamp.debit_card_service.exception.custom.AccountNotFoundException;
import com.bootcamp.debit_card_service.exception.custom.BusinessLogicException;
import com.bootcamp.debit_card_service.exception.custom.DebitCardNotFoundException;
import com.bootcamp.debit_card_service.mapper.DebitCardMapper;
import com.bootcamp.debit_card_service.model.document.AccountSnapshot;
import com.bootcamp.debit_card_service.model.document.CreditSnapshot;
import com.bootcamp.debit_card_service.model.document.DebitCard;
import com.bootcamp.debit_card_service.model.enums.AccountType;
import com.bootcamp.debit_card_service.repository.AccountSnapshotRepository;
import com.bootcamp.debit_card_service.repository.CreditSnapshotRepository;
import com.bootcamp.debit_card_service.repository.DebitCardRepository;
import com.bootcamp.debit_card_service.service.interfaces.DebitCardService;
import com.bootcamp.debit_card_service.util.CardNumberGenerator;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebitCardServiceImpl implements DebitCardService {

    private static final Set<AccountType> ALLOWED_ACCOUNT_TYPES = EnumSet.of(AccountType.SAVINGS, AccountType.CHECKING);

    private final DebitCardRepository debitCardRepository;
    private final AccountSnapshotRepository accountSnapshotRepository;
    private final CreditSnapshotRepository creditSnapshotRepository;
    private final DebitCardMapper debitCardMapper;
    private final CardNumberGenerator cardNumberGenerator;
    private final DebitCardEventPublisher debitCardEventPublisher;

    @Override
    public Single<DebitCardResponse> create(DebitCardRequest debitCardRequest) {
        log.info("Creating debit card for customer {} with main account {}",
                debitCardRequest.customerId(), debitCardRequest.mainAccountId());
        List<String> accountIds = buildAccountIds(debitCardRequest);
        return validateNoOverdueDebt(debitCardRequest.customerId())
                .andThen(validateAccounts(debitCardRequest.customerId(), accountIds))
                .andThen(generateUniqueCardNumber())
                .flatMap(cardNumber -> debitCardRepository.save(
                        buildDebitCard(debitCardRequest, accountIds, cardNumber)))
                .flatMap(saved -> debitCardEventPublisher.publishDebitCardCreated(saved).andThen(Single.just(saved)))
                .map(debitCardMapper::toDebitCardResponse);
    }

    @Override
    public Single<DebitCardResponse> findById(String id) {
        log.debug("Finding debit card {}", id);
        return findDebitCard(id)
                .map(debitCardMapper::toDebitCardResponse);
    }

    @Override
    public Flowable<DebitCardResponse> findByCustomerId(String customerId) {
        log.debug("Finding debit cards of customer {}", customerId);
        return debitCardRepository.findByCustomerId(customerId)
                .map(debitCardMapper::toDebitCardResponse);
    }

    @Override
    public Single<DebitCardBalanceResponse> getBalance(String id) {
        log.debug("Getting main account balance of debit card {}", id);
        return findDebitCard(id)
                .flatMap(debitCard -> accountSnapshotRepository.findById(debitCard.getMainAccountId())
                        .switchIfEmpty(Single.error(new AccountNotFoundException(debitCard.getMainAccountId())))
                        .map(account -> debitCardMapper.toBalanceResponse(debitCard, account)));
    }

    private Single<DebitCard> findDebitCard(String id) {
        return debitCardRepository.findById(id)
                .switchIfEmpty(Single.error(new DebitCardNotFoundException(id)));
    }

    private List<String> buildAccountIds(DebitCardRequest debitCardRequest) {
        List<String> accountIds = new ArrayList<>();
        accountIds.add(debitCardRequest.mainAccountId());
        if (debitCardRequest.additionalAccountIds() != null) {
            accountIds.addAll(debitCardRequest.additionalAccountIds());
        }
        return accountIds;
    }

    private Completable validateNoOverdueDebt(String customerId) {
        return creditSnapshotRepository.findByCustomerId(customerId)
                .any(this::isOverdue)
                .flatMapCompletable(hasOverdueDebt -> hasOverdueDebt
                        ? Completable.error(new BusinessLogicException("Customer has overdue debt"))
                        : Completable.complete());
    }

    private boolean isOverdue(CreditSnapshot snapshot) {
        return snapshot.getOutstandingBalance() != null
                && snapshot.getOutstandingBalance().compareTo(BigDecimal.ZERO) > 0
                && snapshot.getDueDate() != null
                && snapshot.getDueDate().isBefore(LocalDate.now());
    }

    private Completable validateAccounts(String customerId, List<String> accountIds) {
        if (accountIds.stream().distinct().count() != accountIds.size()) {
            return Completable.error(new BusinessLogicException("An account cannot be linked twice to the same card"));
        }
        return Flowable.fromIterable(accountIds)
                .concatMapCompletable(accountId -> accountSnapshotRepository.findById(accountId)
                        .switchIfEmpty(Single.error(new BusinessLogicException("Account not found: " + accountId)))
                        .flatMapCompletable(account -> validateAccount(account, customerId)));
    }

    private Completable validateAccount(AccountSnapshot account, String customerId) {
        if (!customerId.equals(account.getCustomerId())) {
            return Completable.error(new BusinessLogicException(
                    "Account " + account.getAccountId() + " does not belong to customer " + customerId));
        }
        if (!ALLOWED_ACCOUNT_TYPES.contains(account.getAccountType())) {
            return Completable.error(new BusinessLogicException(
                    "Only savings and checking accounts can be linked to a debit card"));
        }
        return Completable.complete();
    }

    private Single<String> generateUniqueCardNumber() {
        return Single.defer(() -> {
            String cardNumber = cardNumberGenerator.generate();
            return debitCardRepository.existsByCardNumber(cardNumber)
                    .flatMap(exists -> exists
                            ? generateUniqueCardNumber()
                            : Single.just(cardNumber));
        });
    }

    private DebitCard buildDebitCard(DebitCardRequest debitCardRequest, List<String> accountIds, String cardNumber) {
        return DebitCard.builder()
                .cardNumber(cardNumber)
                .customerId(debitCardRequest.customerId())
                .mainAccountId(debitCardRequest.mainAccountId())
                .accountIds(accountIds)
                .createdAt(LocalDateTime.now())
                .build();
    }
}
