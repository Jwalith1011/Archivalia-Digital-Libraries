package com.elibrary.book.service;

import com.elibrary.book.dto.BookRequest;
import com.elibrary.book.dto.BookResponse;
import com.elibrary.book.entity.Book;
import com.elibrary.book.repository.BookRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class BookService {

    private final BookRepository bookRepository;

    public BookService(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    @Transactional
    public BookResponse addBook(BookRequest request) {
        String normalizedIsbn = request.getIsbn().trim();
        if (bookRepository.existsByIsbn(normalizedIsbn)) {
            throw new IllegalArgumentException("A book with ISBN '" + normalizedIsbn + "' already exists");
        }

        int total = request.getTotalCopies();
        int available = request.getAvailableCopies() != null ? request.getAvailableCopies() : total;
        if (available < 0) {
            throw new IllegalArgumentException("Available copies cannot be negative");
        }
        if (available > total) {
            throw new IllegalArgumentException("Available copies (" + available + ") cannot exceed total copies (" + total + ")");
        }

        Book book = new Book(
                request.getTitle().trim(),
                request.getAuthor().trim(),
                request.getCategory().trim(),
                normalizedIsbn,
                request.getPublisher() != null ? request.getPublisher().trim() : null,
                total,
                available,
                request.getShelfLocation() != null ? request.getShelfLocation().trim() : null
        );

        Book saved = bookRepository.save(book);
        return BookResponse.fromEntity(saved);
    }

    public List<BookResponse> getAllBooks() {
        return bookRepository.findAll()
                .stream()
                .map(BookResponse::fromEntity)
                .collect(Collectors.toList());
    }

    public BookResponse getBookById(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Book not found with id: " + id));
        return BookResponse.fromEntity(book);
    }

    public List<BookResponse> searchBooks(String query) {
        if (query == null || query.isBlank()) {
            return getAllBooks();
        }
        String q = query.trim();
        return bookRepository.findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCaseOrCategoryContainingIgnoreCase(q, q, q)
                .stream()
                .map(BookResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public BookResponse reduceStock(Long id) {
        int updatedRows = bookRepository.decrementAvailableCopiesIfAvailable(id);
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Book not found with id: " + id));

        if (updatedRows == 0) {
            throw new IllegalStateException("Book '" + book.getTitle() + "' is currently out of stock");
        }

        return BookResponse.fromEntity(book);
    }

    @Transactional
    public BookResponse restoreStock(Long id) {
        bookRepository.incrementAvailableCopiesIfBelowTotal(id);
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Book not found with id: " + id));

        return BookResponse.fromEntity(book);
    }

    @Transactional
    public BookResponse updateBook(Long id, BookRequest request) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Book not found with id: " + id));

        String normalizedIsbn = request.getIsbn().trim();
        if (!book.getIsbn().equals(normalizedIsbn) && bookRepository.existsByIsbn(normalizedIsbn)) {
            throw new IllegalArgumentException("A book with ISBN '" + normalizedIsbn + "' already exists");
        }

        int checkedOutCopies = Math.max(0, book.getTotalCopies() - book.getAvailableCopies());
        int newTotal = request.getTotalCopies();
        if (newTotal < checkedOutCopies) {
            throw new IllegalArgumentException(
                    "Total copies (" + newTotal + ") cannot be less than currently borrowed copies (" + checkedOutCopies + ")");
        }

        int maxAllowedAvailable = newTotal - checkedOutCopies;
        int newAvailable;
        if (request.getAvailableCopies() != null) {
            newAvailable = request.getAvailableCopies();
            if (newAvailable < 0) {
                throw new IllegalArgumentException("Available copies cannot be negative");
            }
            if (newAvailable > newTotal) {
                throw new IllegalArgumentException("Available copies (" + newAvailable + ") cannot exceed total copies (" + newTotal + ")");
            }
            if (newAvailable > maxAllowedAvailable) {
                throw new IllegalArgumentException(
                        "Available copies (" + newAvailable + ") cannot exceed unborrowed copies (" + maxAllowedAvailable + ")");
            }
        } else {
            newAvailable = maxAllowedAvailable;
        }

        book.setTitle(request.getTitle().trim());
        book.setAuthor(request.getAuthor().trim());
        book.setCategory(request.getCategory().trim());
        book.setIsbn(normalizedIsbn);
        book.setPublisher(request.getPublisher() != null ? request.getPublisher().trim() : null);
        book.setTotalCopies(newTotal);
        book.setAvailableCopies(newAvailable);
        book.setShelfLocation(request.getShelfLocation() != null ? request.getShelfLocation().trim() : null);

        return BookResponse.fromEntity(bookRepository.save(book));
    }

    public Page<BookResponse> getBooksPaged(String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return bookRepository.findAll(pageable).map(BookResponse::fromEntity);
        }
        String q = query.trim();
        return bookRepository
                .findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCaseOrCategoryContainingIgnoreCase(q, q, q, pageable)
                .map(BookResponse::fromEntity);
    }

    @Transactional
    public void deleteBook(Long id) {
        if (!bookRepository.existsById(id)) {
            throw new IllegalArgumentException("Book not found with id: " + id);
        }
        bookRepository.deleteById(id);
    }
}