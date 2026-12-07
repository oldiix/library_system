package com.example.library_system.service;

import com.example.library_system.dto.CreateOrderRequest;
import com.example.library_system.dto.OrderLineRequest;
import com.example.library_system.dto.OrderLineResponse;
import com.example.library_system.dto.OrderResponse;
import com.example.library_system.entity.Book;
import com.example.library_system.entity.BookOrder;
import com.example.library_system.entity.BookOrderLine;
import com.example.library_system.entity.OrderStatus;
import com.example.library_system.repository.BookOrderRepository;
import com.example.library_system.repository.BookRepository;
import com.example.library_system.web.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OrderService {

    public static final String CURRENCY = "UAH";
    public static final String ADMIN = "ADMIN";

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final BookOrderRepository orderRepository;
    private final BookRepository bookRepository;
    private final Clock clock;

    @Transactional
    public OrderResponse create(CreateOrderRequest request, AuthenticatedUser user) {
        rejectDuplicateBooks(request.lines());
        BookOrder order = new BookOrder();
        order.setCustomer(user.username());
        order.setStatus(OrderStatus.CREATED);
        order.setOrderedAtUtc(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        order.setCurrency(CURRENCY);
        for (OrderLineRequest lineRequest : request.lines()) {
            order.addLine(reserve(lineRequest));
        }
        OrderPricing.Totals totals = OrderPricing.calculate(order.getLines().stream()
                .map(line -> new OrderPricing.Line(line.getUnitPrice(), line.getQuantity()))
                .toList());
        order.setTotalQuantity(totals.totalQuantity());
        order.setSubtotal(totals.subtotal());
        order.setDiscountPercent(totals.discountPercent());
        order.setDiscountAmount(totals.discountAmount());
        order.setTotal(totals.total());
        BookOrder saved = orderRepository.save(order);
        log.info("Order {} created by {}: {} copies, total {} {}", saved.getId(), saved.getCustomer(),
                saved.getTotalQuantity(), saved.getTotal(), saved.getCurrency());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id, AuthenticatedUser user) {
        return toResponse(getAccessibleOrder(id, user));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> list(AuthenticatedUser user) {
        List<BookOrder> orders = user.hasRole(ADMIN)
                ? orderRepository.findAllByOrderByIdDesc()
                : orderRepository.findByCustomerOrderByIdDesc(user.username());
        return orders.stream().map(OrderService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BookOrder getAccessibleOrder(Long id, AuthenticatedUser user) {
        BookOrder order = orderRepository.findWithLinesById(id).orElseThrow(() -> notFound(id));
        if (!order.getCustomer().equals(user.username()) && !user.hasRole(ADMIN)) {
            log.warn("User {} tried to read order {} of {}", user.username(), id, order.getCustomer());
            throw notFound(id);
        }
        return order;
    }

    private BookOrderLine reserve(OrderLineRequest request) {
        Book book = bookRepository.findByIdForUpdate(request.bookId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Книгу з id " + request.bookId() + " не знайдено"));
        if (book.getPrice() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Книга \"" + book.getTitle() + "\" не має ціни і не продається");
        }
        if (book.getAvailableCopies() < request.quantity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Недостатньо примірників книги \"" + book.getTitle() + "\": доступно "
                            + book.getAvailableCopies() + ", замовлено " + request.quantity());
        }
        book.setAvailableCopies(book.getAvailableCopies() - request.quantity());
        BookOrderLine line = new BookOrderLine();
        line.setBookId(book.getId());
        line.setTitle(book.getTitle());
        line.setIsbn(book.getIsbn());
        line.setAuthorName(book.getAuthor().getFirstName() + " " + book.getAuthor().getLastName());
        line.setUnitPrice(book.getPrice());
        line.setQuantity(request.quantity());
        line.setLineTotal(OrderPricing.lineTotal(book.getPrice(), request.quantity()));
        return line;
    }

    private static void rejectDuplicateBooks(List<OrderLineRequest> lines) {
        Set<Long> seen = new HashSet<>();
        for (OrderLineRequest line : lines) {
            if (!seen.add(line.bookId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Книга з id " + line.bookId() + " вказана в замовленні двічі");
            }
        }
    }

    private static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Замовлення з id " + id + " не знайдено");
    }

    static OrderResponse toResponse(BookOrder order) {
        List<OrderLineResponse> lines = order.getLines().stream()
                .map(line -> new OrderLineResponse(line.getLineNo(), line.getBookId(), line.getTitle(),
                        line.getIsbn(), line.getAuthorName(), line.getUnitPrice(), line.getQuantity(),
                        line.getLineTotal()))
                .toList();
        return new OrderResponse(order.getId(), order.getCustomer(), order.getStatus().name(),
                order.getOrderedAtUtc().toInstant(ZoneOffset.UTC), order.getCurrency(),
                order.getTotalQuantity(), order.getSubtotal(), order.getDiscountPercent(),
                order.getDiscountAmount(), order.getTotal(), lines);
    }
}
