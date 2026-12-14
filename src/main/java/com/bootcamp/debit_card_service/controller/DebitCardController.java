package com.bootcamp.debit_card_service.controller;

import com.bootcamp.debit_card_service.dto.response.DebitCardBalanceResponse;
import com.bootcamp.debit_card_service.dto.response.DebitCardMovementResponse;
import com.bootcamp.debit_card_service.dto.request.DebitCardPaymentRequest;
import com.bootcamp.debit_card_service.dto.request.DebitCardRequest;
import com.bootcamp.debit_card_service.dto.response.DebitCardResponse;
import com.bootcamp.debit_card_service.service.interfaces.DebitCardPaymentService;
import com.bootcamp.debit_card_service.service.interfaces.DebitCardService;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/debit-cards")
@RequiredArgsConstructor
public class DebitCardController {

    private final DebitCardService debitCardService;
    private final DebitCardPaymentService debitCardPaymentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Single<DebitCardResponse> create(@Valid @RequestBody DebitCardRequest debitCardRequest) {
        return debitCardService.create(debitCardRequest);
    }

    @GetMapping("/{id}")
    public Single<DebitCardResponse> findById(@PathVariable String id) {
        return debitCardService.findById(id);
    }

    @GetMapping("/customer/{customerId}")
    public Flowable<DebitCardResponse> findByCustomerId(@PathVariable String customerId) {
        return debitCardService.findByCustomerId(customerId);
    }

    @GetMapping("/{id}/balance")
    public Single<DebitCardBalanceResponse> getBalance(@PathVariable String id) {
        return debitCardService.getBalance(id);
    }

    @PostMapping("/{id}/payments")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Single<DebitCardMovementResponse> pay(@PathVariable String id,
                                                 @Valid @RequestBody DebitCardPaymentRequest paymentRequest) {
        return debitCardPaymentService.pay(id, paymentRequest);
    }

    @GetMapping("/{id}/payments/{paymentId}")
    public Single<DebitCardMovementResponse> findPayment(@PathVariable String id, @PathVariable String paymentId) {
        return debitCardPaymentService.findPayment(id, paymentId);
    }

    @GetMapping("/{id}/movements/latest")
    public Flowable<DebitCardMovementResponse> findLatestMovements(@PathVariable String id) {
        return debitCardPaymentService.findLatestMovements(id);
    }
}
