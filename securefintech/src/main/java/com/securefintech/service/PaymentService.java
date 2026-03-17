package com.securefintech.service;

import com.securefintech.exception.PaymentException;
import com.securefintech.model.PaymentRequest;
import com.securefintech.model.PaymentResponse;
import com.securefintech.model.Transaction;
import com.securefintech.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final TransactionRepository transactionRepository;
    private final EncryptionService encryptionService;

    @Transactional
    public PaymentResponse processPayment(PaymentRequest request) {
        // Idempotency check
        return transactionRepository.findByIdempotencyKey(request.getIdempotencyKey())
                .map(existing -> {
                    log.warn("Duplicate payment request detected: key={}", request.getIdempotencyKey());
                    return toResponse(existing, "Duplicate request - returning existing transaction");
                })
                .orElseGet(() -> createNewTransaction(request));
    }

    private PaymentResponse createNewTransaction(PaymentRequest request) {
        Transaction tx = new Transaction();
        tx.setIdempotencyKey(request.getIdempotencyKey());
        tx.setMerchantId(request.getMerchantId());
        tx.setAmount(request.getAmount());
        tx.setCurrency(request.getCurrency());
        tx.setMaskedCardNumber(encryptionService.maskCardNumber(request.getCardNumber()));
        tx.setEncryptedCardData(encryptionService.encrypt(
                request.getCardNumber() + "|" + request.getCardExpiry() + "|" + request.getCvv()
        ));
        tx.setStatus(Transaction.TransactionStatus.PENDING);

        try {
            boolean approved = simulatePaymentProcessor(request);
            tx.setStatus(approved ? Transaction.TransactionStatus.SUCCESS : Transaction.TransactionStatus.FAILED);
            if (!approved) tx.setFailureReason("Declined by payment processor");
        } catch (Exception e) {
            tx.setStatus(Transaction.TransactionStatus.FAILED);
            tx.setFailureReason("Processing error: " + e.getMessage());
            log.error("Payment processing error for key={}", request.getIdempotencyKey(), e);
        }

        Transaction saved = transactionRepository.save(tx);
        log.info("Transaction saved: id={}, status={}, merchant={}", saved.getId(), saved.getStatus(), saved.getMerchantId());
        return toResponse(saved, saved.getStatus() == Transaction.TransactionStatus.SUCCESS ? "Payment successful" : saved.getFailureReason());
    }

    // Simulates an external payment processor call
    private boolean simulatePaymentProcessor(PaymentRequest request) {
        if (request.getCardNumber().startsWith("0000")) {
            throw new PaymentException("Invalid card number");
        }
        // Simulate decline for test card
        return !request.getCardNumber().equals("4000000000000002");
    }

    private PaymentResponse toResponse(Transaction tx, String message) {
        return new PaymentResponse(
                tx.getId(),
                tx.getStatus().name(),
                tx.getAmount(),
                tx.getCurrency(),
                tx.getMaskedCardNumber(),
                tx.getCreatedAt(),
                message
        );
    }
}
