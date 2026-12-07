package com.example.library_system.repository;

import com.example.library_system.entity.Book;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    boolean existsByAuthorId(Long authorId);

    @Query("select b from Book b join fetch b.author order by b.title, b.id")
    List<Book> findForReport(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);

    List<Book> findByIsbn(String isbn);

    List<Book> findByAvailableCopiesLessThanEqualOrderByTitleAsc(Integer threshold);
}