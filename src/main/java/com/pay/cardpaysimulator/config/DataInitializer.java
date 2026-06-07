package com.pay.cardpaysimulator.config;

import com.pay.cardpaysimulator.model.Card;
import com.pay.cardpaysimulator.repository.CardRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final CardRepository cardRepository;

    @Override
    public void run(String... args) {
        if (cardRepository.count() > 0) {
            return;
        }

        List<Card> testCards = List.of(
            // Always approved
            card("4242424242424242", "Always Approved Visa",      LocalDate.now().plusYears(2),  "123", "10000.00"),
            card("5555555555554444", "Always Approved Mastercard", LocalDate.now().plusYears(1),  "456",  "5000.00"),

            // Always declined (special card numbers)
            card("4000000000000002", "Always Declined",            LocalDate.now().plusYears(2),  "789",  "1000.00"),
            card("4000000000000010", "Always Declined",            LocalDate.now().plusYears(1),  "321",  "2000.00"),

            // Processing error (special card numbers)
            card("4000000000000341", "Processing Error",           LocalDate.now().plusYears(2),  "456",  "3000.00"),
            card("4000000000000119", "Processing Error",           LocalDate.now().plusYears(1),  "789",  "4000.00"),

            // Insufficient funds (very low balance)
            card("4000000000009995", "Insufficient Funds",         LocalDate.now().plusYears(2),  "123",    "10.00"),
            card("4000000000009987", "Insufficient Funds",         LocalDate.now().plusYears(1),  "456",     "5.00"),

            // Expired cards (past expiry date)
            card("4000000000000069", "Expired Card",               LocalDate.now().minusMonths(1), "789", "1000.00"),
            card("4000000000000127", "Expired Card",               LocalDate.now().minusDays(1),   "321", "2000.00")
        );

        cardRepository.saveAll(testCards);
        log.info("Seeded {} test cards on startup", testCards.size());
    }

    private Card card(String number, String holder, LocalDate expiry, String cvv, String balance) {
        return Card.builder()
                .cardNumber(number)
                .cardholderName(holder)
                .expirationDate(expiry)
                .cvv(cvv)
                .balance(new BigDecimal(balance))
                .build();
    }
}
