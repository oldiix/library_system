package com.example.library_system.service;

import com.example.library_system.auditing.SecurityAuditorAware;
import com.example.library_system.config.JpaAuditingConfig;
import com.example.library_system.dto.CreateOrderRequest;
import com.example.library_system.dto.OrderLineRequest;
import com.example.library_system.dto.OrderResponse;
import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.repository.AuthorRepository;
import com.example.library_system.repository.BookRepository;
import com.example.library_system.web.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({OrderService.class, JpaAuditingConfig.class, SecurityAuditorAware.class,
        OrderServiceIntegrationTest.FixedClockConfig.class})
class OrderServiceIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-12-07T22:30:00Z");
    private static final AuthenticatedUser BOB = new AuthenticatedUser("bob", List.of("USER"));
    private static final AuthenticatedUser CAROL = new AuthenticatedUser("carol", List.of("USER"));
    private static final AuthenticatedUser ALICE = new AuthenticatedUser("alice", List.of("ADMIN", "USER"));

    @Autowired
    private OrderService orderService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private DataSource dataSource;

    private final List<Long> createdBooks = new ArrayList<>();
    private Author author;

    @BeforeEach
    void setUp() {
        Author newAuthor = new Author();
        newAuthor.setFirstName("Ліна");
        newAuthor.setLastName("Костенко");
        newAuthor.setCountry("Україна");
        author = authorRepository.saveAndFlush(newAuthor);
    }

    @AfterEach
    void cleanUp() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM book_order_lines");
        jdbc.update("DELETE FROM book_orders");
        createdBooks.forEach(id -> jdbc.update("DELETE FROM books WHERE id = ?", id));
        jdbc.update("DELETE FROM authors WHERE id = ?", author.getId());
        jdbc.update("DELETE FROM books_aud");
        jdbc.update("DELETE FROM authors_aud");
        jdbc.update("DELETE FROM revinfo");
    }

    @Test
    void create_storesSnapshotTotalsAndUtcTimeAndReservesCopies() {
        Book marusia = saveBook("Маруся Чурай", "250.00", 10);
        Book berestechko = saveBook("Берестечко", "180.00", 4);

        OrderResponse order = orderService.create(request(line(marusia, 2), line(berestechko, 1)), BOB);

        assertThat(order.id()).isNotNull();
        assertThat(order.customer()).isEqualTo("bob");
        assertThat(order.status()).isEqualTo("CREATED");
        assertThat(order.orderedAt()).isEqualTo(NOW);
        assertThat(order.currency()).isEqualTo("UAH");
        assertThat(order.totalQuantity()).isEqualTo(3);
        assertThat(order.subtotal()).isEqualByComparingTo("680.00");
        assertThat(order.discountPercent()).isEqualTo(5);
        assertThat(order.discountAmount()).isEqualByComparingTo("34.00");
        assertThat(order.total()).isEqualByComparingTo("646.00");
        assertThat(order.lines()).hasSize(2);
        assertThat(order.lines().get(0).lineNo()).isEqualTo(1);
        assertThat(order.lines().get(0).title()).isEqualTo("Маруся Чурай");
        assertThat(order.lines().get(0).authorName()).isEqualTo("Ліна Костенко");
        assertThat(order.lines().get(0).lineTotal()).isEqualByComparingTo("500.00");
        assertThat(copiesOf(marusia)).isEqualTo(8);
        assertThat(copiesOf(berestechko)).isEqualTo(3);
    }

    @Test
    void laterBookChangesDoNotChangeStoredOrder() {
        Book book = saveBook("Сад нетанучих скульптур", "300.00", 5);
        OrderResponse created = orderService.create(request(line(book, 1)), BOB);

        Book changed = bookRepository.findById(book.getId()).orElseThrow();
        changed.setTitle("Нова назва");
        changed.setPrice(new BigDecimal("999.00"));
        bookRepository.saveAndFlush(changed);

        OrderResponse reloaded = orderService.get(created.id(), BOB);
        assertThat(reloaded.lines().get(0).title()).isEqualTo("Сад нетанучих скульптур");
        assertThat(reloaded.lines().get(0).unitPrice()).isEqualByComparingTo("300.00");
        assertThat(reloaded.total()).isEqualByComparingTo("300.00");
    }

    @Test
    void notEnoughCopies_returns409AndRollsBackWholeOrder() {
        Book plenty = saveBook("Мадонна перехресть", "200.00", 5);
        Book scarce = saveBook("Гіацинтове сонце", "150.00", 2);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.create(request(line(plenty, 1), line(scarce, 3)), BOB));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(error.getReason()).contains("доступно 2, замовлено 3");
        assertThat(copiesOf(plenty)).isEqualTo(5);
        assertThat(copiesOf(scarce)).isEqualTo(2);
        assertThat(orderService.list(BOB)).isEmpty();
    }

    @Test
    void bookWithoutPrice_returns422() {
        Book book = saveBook("Без ціни", null, 5);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.create(request(line(book, 1)), BOB));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void unknownBook_returns404() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.create(new CreateOrderRequest(List.of(new OrderLineRequest(987654L, 1))), BOB));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void sameBookTwice_returns400() {
        Book book = saveBook("Двічі", "100.00", 5);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.create(request(line(book, 1), line(book, 2)), BOB));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(copiesOf(book)).isEqualTo(5);
    }

    @Test
    void ownerAndAdminCanReadOrderButOtherUserGets404() {
        Book book = saveBook("Інкрустації", "120.00", 5);
        OrderResponse order = orderService.create(request(line(book, 1)), BOB);

        assertThat(orderService.get(order.id(), BOB).id()).isEqualTo(order.id());
        assertThat(orderService.get(order.id(), ALICE).id()).isEqualTo(order.id());
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.get(order.id(), CAROL));
        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void listShowsOwnOrdersAndAdminSeesAll() {
        Book book = saveBook("Вибране", "100.00", 10);
        orderService.create(request(line(book, 1)), BOB);
        orderService.create(request(line(book, 1)), CAROL);

        assertThat(orderService.list(BOB)).extracting(OrderResponse::customer).containsExactly("bob");
        assertThat(orderService.list(CAROL)).extracting(OrderResponse::customer).containsExactly("carol");
        assertThat(orderService.list(ALICE)).extracting(OrderResponse::customer).containsExactly("carol", "bob");
    }

    private Book saveBook(String title, String price, int copies) {
        Book book = new Book();
        book.setTitle(title);
        book.setIsbn("978-966-00-" + String.format("%04d", createdBooks.size() + 1) + "-0");
        book.setPublicationYear(1990);
        book.setAvailableCopies(copies);
        book.setPrice(price == null ? null : new BigDecimal(price));
        book.setAuthor(author);
        book = bookRepository.saveAndFlush(book);
        createdBooks.add(book.getId());
        return book;
    }

    private int copiesOf(Book book) {
        return bookRepository.findById(book.getId()).orElseThrow().getAvailableCopies();
    }

    private static OrderLineRequest line(Book book, int quantity) {
        return new OrderLineRequest(book.getId(), quantity);
    }

    private static CreateOrderRequest request(OrderLineRequest... lines) {
        return new CreateOrderRequest(List.of(lines));
    }

    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneId.of("Europe/Kyiv"));
        }
    }
}
