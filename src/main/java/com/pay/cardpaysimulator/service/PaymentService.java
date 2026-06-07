package com.pay.cardpaysimulator.service;

import com.pay.cardpaysimulator.dto.PaymentRequest;
import com.pay.cardpaysimulator.dto.PaymentResponse;
import com.pay.cardpaysimulator.model.Card;
import com.pay.cardpaysimulator.model.Transaction;
import com.pay.cardpaysimulator.model.TransactionStatus;
import com.pay.cardpaysimulator.repository.CardRepository;
import com.pay.cardpaysimulator.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;

    // Cards that always decline regardless of balance/cvv
    private static final java.util.Set<String> ALWAYS_DECLINED_CARDS = java.util.Set.of(
        "4000000000000002", "4000000000000010"
    );

    // Cards that simulate a processing error
    private static final java.util.Set<String> PROCESSING_ERROR_CARDS = java.util.Set.of(
        "4000000000000341", "4000000000000119"
    );

    @Transactional
    public PaymentResponse processPayment(PaymentRequest request) {
        LocalDateTime now = LocalDateTime.now();
        try {
            Card card = cardRepository.findByCardNumber(request.getCardNumber())
                    .orElseThrow(() -> new IllegalArgumentException("Card not found"));

            // Simulate processing error cards
            if (PROCESSING_ERROR_CARDS.contains(card.getCardNumber())) {
                Transaction errTx = saveTransaction(card, request.getAmount(), TransactionStatus.FAILED, request.getDescription(), now);
                return PaymentResponse.builder()
                        .status(TransactionStatus.FAILED)
                        .message("A processing error occurred. Please try again.")
                        .transactionId(errTx.getId())
                        .timestamp(now)
                        .build();
            }

            if (isCardExpired(card.getExpirationDate())) {
                Transaction declinedTx = saveTransaction(card, request.getAmount(), TransactionStatus.DECLINED, request.getDescription(), now);
                return PaymentResponse.builder()
                        .status(TransactionStatus.DECLINED)
                        .message("Card is expired")
                        .transactionId(declinedTx.getId())
                        .timestamp(now)
                        .build();
            }

            if (!card.getCvv().equals(request.getCvv())) {
                return PaymentResponse.builder()
                        .status(TransactionStatus.DECLINED)
                        .message("Invalid CVV")
                        .timestamp(now)
                        .build();
            }

            // Simulate always-declined cards
            if (ALWAYS_DECLINED_CARDS.contains(card.getCardNumber())) {
                Transaction declinedTx = saveTransaction(card, request.getAmount(), TransactionStatus.DECLINED, request.getDescription(), now);
                return PaymentResponse.builder()
                        .status(TransactionStatus.DECLINED)
                        .message("Your card was declined")
                        .transactionId(declinedTx.getId())
                        .timestamp(now)
                        .build();
            }

            if (card.getBalance().compareTo(request.getAmount()) < 0) {
                Transaction declinedTx = saveTransaction(card, request.getAmount(), TransactionStatus.DECLINED, request.getDescription(), now);
                return PaymentResponse.builder()
                        .status(TransactionStatus.DECLINED)
                        .message("Insufficient funds")
                        .transactionId(declinedTx.getId())
                        .timestamp(now)
                        .build();
            }

            Transaction transaction = saveTransaction(card, request.getAmount(), TransactionStatus.APPROVED, request.getDescription(), now);

            card.setBalance(card.getBalance().subtract(request.getAmount()));
            cardRepository.save(card);

            return PaymentResponse.builder()
                    .status(TransactionStatus.APPROVED)
                    .message("Payment processed successfully")
                    .transactionId(transaction.getId())
                    .timestamp(now)
                    .build();

        } catch (Exception e) {
            return PaymentResponse.builder()
                    .status(TransactionStatus.FAILED)
                    .message("Payment processing failed: " + e.getMessage())
                    .timestamp(now)
                    .build();
        }
    }

    private Transaction saveTransaction(Card card, BigDecimal amount, TransactionStatus status, String description, LocalDateTime timestamp) {
        Transaction tx = Transaction.builder()
                .card(card)
                .amount(amount)
                .status(status)
                .timestamp(timestamp)
                .description(description)
                .build();
        return transactionRepository.save(tx);
    }

    private boolean isCardExpired(LocalDate expirationDate) {
        return expirationDate.isBefore(LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<Transaction> getAllTransactions() {
        return transactionRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Transaction> getTransactionById(Long transactionId) {
        return transactionRepository.findById(transactionId);
    }

    @Transactional(readOnly = true)
    public List<Transaction> getTransactionsByCardNumber(String cardNumber) {
        return transactionRepository.findByCardCardNumber(cardNumber);
    }

    @Transactional
    public PaymentResponse processRefund(Long transactionId) {
        LocalDateTime now = LocalDateTime.now();
        try {
            Transaction transaction = transactionRepository.findById(transactionId)
                    .orElseThrow(() -> new IllegalArgumentException("Transaction not found"));

            if (transaction.getStatus() != TransactionStatus.APPROVED) {
                return PaymentResponse.builder()
                        .status(TransactionStatus.DECLINED)
                        .message("Cannot refund a non-approved transaction")
                        .transactionId(transactionId)
                        .timestamp(now)
                        .build();
            }

            Card card = transaction.getCard();
            card.setBalance(card.getBalance().add(transaction.getAmount()));
            cardRepository.save(card);

            transaction.setStatus(TransactionStatus.REFUNDED);
            transactionRepository.save(transaction);

            return PaymentResponse.builder()
                    .status(TransactionStatus.REFUNDED)
                    .message("Refund processed successfully")
                    .transactionId(transaction.getId())
                    .timestamp(now)
                    .build();

        } catch (Exception e) {
            return PaymentResponse.builder()
                    .status(TransactionStatus.FAILED)
                    .message("Refund processing failed: " + e.getMessage())
                    .timestamp(now)
                    .build();
        }
    }

    @Transactional(readOnly = true)
    public Optional<String> getTransactionStatus(Long transactionId) {
        return transactionRepository.findById(transactionId)
                .map(transaction -> transaction.getStatus().name());
    }
} 