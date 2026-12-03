package com.example.library_system.partner;

import com.example.common.dto.BookDiscount;
import com.example.common.dto.BookRating;
import com.example.common.dto.StoreOffer;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Primary
@Component
@RequiredArgsConstructor
public class ResilientPartnerLookup implements RatingLookup, OfferLookup, DiscountLookup {

    public static final String PARTNER = "partner";
    public static final String CIRCUIT_OPEN_MESSAGE =
            "Зв'язок з партнером тимчасово призупинено: після серії збоїв автоматичний вимикач розімкнено, повторіть запит пізніше";

    private final PartnerClient partnerClient;

    @Override
    @Retry(name = PARTNER)
    @CircuitBreaker(name = PARTNER, fallbackMethod = "ratingWhenCircuitOpen")
    public BookRating findRating(String isbn) {
        return partnerClient.findRating(isbn);
    }

    @Override
    @Retry(name = PARTNER)
    @CircuitBreaker(name = PARTNER, fallbackMethod = "offerWhenCircuitOpen")
    public StoreOffer findOffer(String isbn) {
        return partnerClient.findOffer(isbn);
    }

    @Override
    @Retry(name = PARTNER)
    @CircuitBreaker(name = PARTNER, fallbackMethod = "discountWhenCircuitOpen")
    public BookDiscount findDiscount(String isbn) {
        return partnerClient.findDiscount(isbn);
    }

    private BookRating ratingWhenCircuitOpen(String isbn, CallNotPermittedException exception) {
        throw circuitOpen(exception);
    }

    private StoreOffer offerWhenCircuitOpen(String isbn, CallNotPermittedException exception) {
        throw circuitOpen(exception);
    }

    private BookDiscount discountWhenCircuitOpen(String isbn, CallNotPermittedException exception) {
        throw circuitOpen(exception);
    }

    private static PartnerCircuitOpenException circuitOpen(CallNotPermittedException exception) {
        return new PartnerCircuitOpenException(CIRCUIT_OPEN_MESSAGE, exception);
    }
}
