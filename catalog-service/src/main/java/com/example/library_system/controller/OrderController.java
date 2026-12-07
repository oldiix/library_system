package com.example.library_system.controller;

import com.example.library_system.dto.CreateOrderRequest;
import com.example.library_system.dto.OrderResponse;
import com.example.library_system.service.OrderService;
import com.example.library_system.web.AuthenticatedUser;
import com.example.library_system.web.CurrentUser;
import com.example.library_system.web.PostCreated;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostCreated
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request, @CurrentUser AuthenticatedUser user) {
        return orderService.create(request, user);
    }

    @GetMapping
    public List<OrderResponse> list(@CurrentUser AuthenticatedUser user) {
        return orderService.list(user);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id, @CurrentUser AuthenticatedUser user) {
        return orderService.get(id, user);
    }
}
