package com.example.library_system.repository;

import com.example.library_system.entity.BookOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookOrderRepository extends JpaRepository<BookOrder, Long> {

    @EntityGraph(attributePaths = "lines")
    Optional<BookOrder> findWithLinesById(Long id);

    @EntityGraph(attributePaths = "lines")
    List<BookOrder> findByCustomerOrderByIdDesc(String customer);

    @EntityGraph(attributePaths = "lines")
    List<BookOrder> findAllByOrderByIdDesc();
}
