package com.example.library_system.partner;

import com.example.common.dto.BookRating;
import com.example.common.dto.StoreOffer;
import com.example.library_system.config.ResilienceLoggingConfig;
import io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.io.IOException;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class ResilientPartnerLookupRetryTest {

    private static final String KOBZAR = "978-966-01-0001-1";

    private final PartnerClient partnerClient = mock(PartnerClient.class);

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AopAutoConfiguration.class, RetryAutoConfiguration.class))
            .withUserConfiguration(ResilienceLoggingConfig.class, ResilientPartnerLookup.class)
            .withBean(PartnerClient.class, () -> partnerClient)
            .withPropertyValues(
                    "resilience4j.retry.instances.partner.max-attempts=3",
                    "resilience4j.retry.instances.partner.wait-duration=10ms",
                    "resilience4j.retry.instances.partner.retry-exceptions[0]="
                            + PartnerUnavailableException.class.getName(),
                    "resilience4j.retry.instances.partner.ignore-exceptions[0]="
                            + PartnerDataNotFoundException.class.getName());

    @Test
    void transientFailures_areRetriedUntilSuccess(CapturedOutput output) {
        StoreOffer offer = new StoreOffer(new BigDecimal("420.00"), true, true);
        when(partnerClient.findOffer(KOBZAR)).thenThrow(unavailable(), unavailable()).thenReturn(offer);

        contextRunner.run(context -> {
            StoreOffer result = context.getBean(OfferLookup.class).findOffer(KOBZAR);

            assertThat(result).isEqualTo(offer);
            verify(partnerClient, times(3)).findOffer(KOBZAR);
        });

        assertThat(output).contains("Retry 'partner': attempt 1 failed", "Retry 'partner': attempt 2 failed",
                "Retry 'partner': succeeded after 2 failed attempt(s)");
    }

    @Test
    void partnerStaysUnavailable_givesUpAfterMaxAttempts(CapturedOutput output) {
        when(partnerClient.findRating(KOBZAR)).thenThrow(unavailable());

        contextRunner.run(context -> {
            RatingLookup lookup = context.getBean(RatingLookup.class);

            assertThrows(PartnerUnavailableException.class, () -> lookup.findRating(KOBZAR));
            verify(partnerClient, times(3)).findRating(KOBZAR);
        });

        assertThat(output).contains("Retry 'partner': giving up after 3 attempts");
    }

    @Test
    void notFound_isNotRetried(CapturedOutput output) {
        when(partnerClient.findDiscount(KOBZAR))
                .thenThrow(new PartnerDataNotFoundException("Партнер не знає книги з ISBN " + KOBZAR));

        contextRunner.run(context -> {
            DiscountLookup lookup = context.getBean(DiscountLookup.class);

            assertThrows(PartnerDataNotFoundException.class, () -> lookup.findDiscount(KOBZAR));
            verify(partnerClient, times(1)).findDiscount(KOBZAR);
        });

        assertThat(output).doesNotContain("Retry 'partner': attempt");
    }

    @Test
    void successOnFirstAttempt_callsPartnerOnce() {
        when(partnerClient.findRating(KOBZAR)).thenReturn(new BookRating(4.8, 312, true));

        contextRunner.run(context -> {
            BookRating rating = context.getBean(RatingLookup.class).findRating(KOBZAR);

            assertThat(rating.reviewsCount()).isEqualTo(312);
            verify(partnerClient, times(1)).findRating(KOBZAR);
        });
    }

    @Test
    void servicesGetTheDecorator_notTheAdapter() {
        contextRunner.run(context -> {
            assertThat(context.getBean(RatingLookup.class)).isInstanceOf(ResilientPartnerLookup.class);
            assertThat(context.getBean(OfferLookup.class)).isInstanceOf(ResilientPartnerLookup.class);
            assertThat(context.getBean(DiscountLookup.class)).isInstanceOf(ResilientPartnerLookup.class);
        });
    }

    private static PartnerUnavailableException unavailable() {
        return new PartnerUnavailableException("Партнер тимчасово недоступний", new IOException("connection refused"));
    }
}
