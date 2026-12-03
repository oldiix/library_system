package com.example.library_system.partner;

import com.example.common.dto.BookRating;
import com.example.common.dto.StoreOffer;
import com.example.library_system.config.ResilienceLoggingConfig;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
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
class ResilientPartnerLookupCircuitBreakerTest {

    private static final String KOBZAR = "978-966-01-0001-1";
    private static final String CB = "resilience4j.circuitbreaker.instances.partner.";
    private static final String RETRY = "resilience4j.retry.instances.partner.";

    private final PartnerClient partnerClient = mock(PartnerClient.class);

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AopAutoConfiguration.class,
                    RetryAutoConfiguration.class, CircuitBreakerAutoConfiguration.class))
            .withUserConfiguration(ResilienceLoggingConfig.class, ResilientPartnerLookup.class)
            .withBean(PartnerClient.class, () -> partnerClient)
            .withPropertyValues(
                    RETRY + "max-attempts=1",
                    RETRY + "retry-exceptions[0]=" + PartnerUnavailableException.class.getName(),
                    CB + "sliding-window-type=COUNT_BASED",
                    CB + "sliding-window-size=4",
                    CB + "minimum-number-of-calls=4",
                    CB + "failure-rate-threshold=50",
                    CB + "wait-duration-in-open-state=200ms",
                    CB + "permitted-number-of-calls-in-half-open-state=2",
                    CB + "automatic-transition-from-open-to-half-open-enabled=false",
                    CB + "record-exceptions[0]=" + PartnerUnavailableException.class.getName(),
                    CB + "ignore-exceptions[0]=" + PartnerDataNotFoundException.class.getName());

    @Test
    void failuresOpenTheCircuit_andNextCallsAreRejectedWithoutReachingPartner(CapturedOutput output) {
        when(partnerClient.findRating(KOBZAR)).thenThrow(unavailable());

        contextRunner.run(context -> {
            RatingLookup lookup = context.getBean(RatingLookup.class);
            failTimes(lookup, 4);

            assertThat(state(context)).isEqualTo(CircuitBreaker.State.OPEN);

            PartnerCircuitOpenException rejected = assertThrows(PartnerCircuitOpenException.class,
                    () -> lookup.findRating(KOBZAR));
            assertThat(rejected).isNotInstanceOf(PartnerUnavailableException.class);
            assertThat(rejected.getCause()).isInstanceOf(CallNotPermittedException.class);
            assertThat(rejected.getMessage()).contains("вимикач");
            verify(partnerClient, times(4)).findRating(KOBZAR);
        });

        assertThat(output).contains("CircuitBreaker 'partner': CLOSED -> OPEN",
                "CircuitBreaker 'partner': call rejected, circuit is open");
    }

    @Test
    void notFound_isNotCountedAsFailure() {
        when(partnerClient.findRating(KOBZAR))
                .thenThrow(new PartnerDataNotFoundException("Партнер не знає книги з ISBN " + KOBZAR));

        contextRunner.run(context -> {
            RatingLookup lookup = context.getBean(RatingLookup.class);
            for (int i = 0; i < 6; i++) {
                assertThrows(PartnerDataNotFoundException.class, () -> lookup.findRating(KOBZAR));
            }

            assertThat(state(context)).isEqualTo(CircuitBreaker.State.CLOSED);
            verify(partnerClient, times(6)).findRating(KOBZAR);
        });
    }

    @Test
    void afterWaitDuration_successfulTrialCallsCloseTheCircuit(CapturedOutput output) {
        StoreOffer offer = new StoreOffer(new BigDecimal("420.00"), true, true);
        when(partnerClient.findOffer(KOBZAR))
                .thenThrow(unavailable(), unavailable(), unavailable(), unavailable())
                .thenReturn(offer);

        contextRunner.run(context -> {
            OfferLookup lookup = context.getBean(OfferLookup.class);
            for (int i = 0; i < 4; i++) {
                assertThrows(PartnerUnavailableException.class, () -> lookup.findOffer(KOBZAR));
            }
            assertThat(state(context)).isEqualTo(CircuitBreaker.State.OPEN);

            Thread.sleep(300);

            assertThat(lookup.findOffer(KOBZAR)).isEqualTo(offer);
            assertThat(state(context)).isEqualTo(CircuitBreaker.State.HALF_OPEN);
            assertThat(lookup.findOffer(KOBZAR)).isEqualTo(offer);
            assertThat(state(context)).isEqualTo(CircuitBreaker.State.CLOSED);
        });

        assertThat(output).contains("CircuitBreaker 'partner': CLOSED -> OPEN",
                "CircuitBreaker 'partner': OPEN -> HALF_OPEN",
                "CircuitBreaker 'partner': HALF_OPEN -> CLOSED");
    }

    @Test
    void failedTrialCalls_openTheCircuitAgain(CapturedOutput output) {
        when(partnerClient.findRating(KOBZAR)).thenThrow(unavailable());

        contextRunner.run(context -> {
            RatingLookup lookup = context.getBean(RatingLookup.class);
            failTimes(lookup, 4);

            Thread.sleep(300);

            failTimes(lookup, 2);
            assertThat(state(context)).isEqualTo(CircuitBreaker.State.OPEN);
        });

        assertThat(output).contains("CircuitBreaker 'partner': HALF_OPEN -> OPEN");
    }

    @Test
    void retriesAreCountedByTheCircuit_andRejectionIsNotRetried() {
        when(partnerClient.findRating(KOBZAR)).thenThrow(unavailable());

        contextRunner
                .withPropertyValues(
                        RETRY + "max-attempts=3",
                        RETRY + "wait-duration=10ms",
                        RETRY + "ignore-exceptions[0]=" + PartnerCircuitOpenException.class.getName())
                .run(context -> {
                    RatingLookup lookup = context.getBean(RatingLookup.class);

                    assertThrows(PartnerUnavailableException.class, () -> lookup.findRating(KOBZAR));
                    assertThrows(PartnerCircuitOpenException.class, () -> lookup.findRating(KOBZAR));

                    verify(partnerClient, times(4)).findRating(KOBZAR);
                    assertThat(state(context)).isEqualTo(CircuitBreaker.State.OPEN);
                });
    }

    @Test
    void healthyPartner_keepsTheCircuitClosed() {
        when(partnerClient.findRating(KOBZAR)).thenReturn(new BookRating(4.8, 312, true));

        contextRunner.run(context -> {
            RatingLookup lookup = context.getBean(RatingLookup.class);
            for (int i = 0; i < 5; i++) {
                assertThat(lookup.findRating(KOBZAR).reviewsCount()).isEqualTo(312);
            }

            assertThat(state(context)).isEqualTo(CircuitBreaker.State.CLOSED);
        });
    }

    private static void failTimes(RatingLookup lookup, int times) {
        for (int i = 0; i < times; i++) {
            assertThrows(PartnerUnavailableException.class, () -> lookup.findRating(KOBZAR));
        }
    }

    private static CircuitBreaker.State state(AssertableApplicationContext context) {
        return context.getBean(CircuitBreakerRegistry.class).circuitBreaker(ResilientPartnerLookup.PARTNER).getState();
    }

    private static PartnerUnavailableException unavailable() {
        return new PartnerUnavailableException("Партнер тимчасово недоступний", new IOException("connection refused"));
    }
}
