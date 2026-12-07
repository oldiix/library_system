package com.example.library_system.controller;

import com.example.library_system.dto.CreateOrderRequest;
import com.example.library_system.dto.OrderLineResponse;
import com.example.library_system.dto.OrderResponse;
import com.example.library_system.service.OrderService;
import com.example.library_system.web.AuthenticatedUser;
import com.example.library_system.web.CurrentUserArgumentResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderControllerTest {

    private static final TestingAuthenticationToken BOB = new TestingAuthenticationToken("bob", null, "ROLE_USER");

    private static final OrderResponse ORDER = new OrderResponse(12L, "bob", "CREATED",
            Instant.parse("2026-12-07T22:30:00Z"), "UAH", 3, new BigDecimal("680.00"), 5,
            new BigDecimal("34.00"), new BigDecimal("646.00"),
            List.of(new OrderLineResponse(1, 7L, "Маруся Чурай", "978-966-00-0001-0", "Ліна Костенко",
                    new BigDecimal("250.00"), 2, new BigDecimal("500.00"))));

    private final OrderService orderService = mock(OrderService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new OrderController(orderService))
                .setCustomArgumentResolvers(new CurrentUserArgumentResolver())
                .build();
    }

    @Test
    void create_returns201WithTotals() throws Exception {
        when(orderService.create(any(CreateOrderRequest.class), eq(new AuthenticatedUser("bob", List.of("USER")))))
                .thenReturn(ORDER);

        mockMvc.perform(post("/api/orders").principal(BOB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[{\"bookId\":7,\"quantity\":2},{\"bookId\":8,\"quantity\":1}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.customer").value("bob"))
                .andExpect(jsonPath("$.discountPercent").value(5))
                .andExpect(jsonPath("$.total").value(646.00))
                .andExpect(jsonPath("$.lines[0].title").value("Маруся Чурай"));
    }

    @Test
    void emptyOrder_returns400() throws Exception {
        mockMvc.perform(post("/api/orders").principal(BOB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andExpect(status().isBadRequest());

        verify(orderService, never()).create(any(), any());
    }

    @Test
    void zeroQuantity_returns400() throws Exception {
        mockMvc.perform(post("/api/orders").principal(BOB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[{\"bookId\":7,\"quantity\":0}]}"))
                .andExpect(status().isBadRequest());

        verify(orderService, never()).create(any(), any());
    }

    @Test
    void get_returnsOrder() throws Exception {
        when(orderService.get(eq(12L), any())).thenReturn(ORDER);

        mockMvc.perform(get("/api/orders/12").principal(BOB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].lineTotal").value(500.00));
    }

    @Test
    void foreignOrder_returns404() throws Exception {
        when(orderService.get(eq(13L), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Замовлення з id 13 не знайдено"));

        mockMvc.perform(get("/api/orders/13").principal(BOB))
                .andExpect(status().isNotFound());
    }

    @Test
    void list_returnsOrders() throws Exception {
        when(orderService.list(any())).thenReturn(List.of(ORDER));

        mockMvc.perform(get("/api/orders").principal(BOB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(12));
    }
}
