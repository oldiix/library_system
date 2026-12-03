package com.example.library_system.partner;

import com.example.common.dto.BookDiscount;
import com.example.common.dto.BookRating;
import com.example.common.dto.StoreOffer;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Primary
@Component
@RequiredArgsConstructor
public class ResilientPartnerLookup implements RatingLookup, OfferLookup, DiscountLookup {

    public static final String PARTNER = "partner";

    private final PartnerClient partnerClient;

    @Override
    @Retry(name = PARTNER)
    public BookRating findRating(String isbn) {
        return partnerClient.findRating(isbn);
    }

    @Override
    @Retry(name = PARTNER)
    public StoreOffer findOffer(String isbn) {
        return partnerClient.findOffer(isbn);
    }

    @Override
    @Retry(name = PARTNER)
    public BookDiscount findDiscount(String isbn) {
        return partnerClient.findDiscount(isbn);
    }
}
