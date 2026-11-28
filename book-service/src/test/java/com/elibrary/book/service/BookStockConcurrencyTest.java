package com.elibrary.book.service;

import com.elibrary.book.dto.BookResponse;
import com.elibrary.book.entity.Book;
import com.elibrary.book.repository.BookRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookStockConcurrencyTest {

    @Mock
    private BookRepository bookRepository;

    @Test
    void concurrentReduceStock_onlyAllowsAvailableCopiesToBeCheckedOut() throws Exception {
        AtomicInteger dbAvailableCopies = new AtomicInteger(1);
        Book book = new Book("Concurrency Book", "Author", "CS", "978-0000000001", "Press", 1, 1, "A-1");
        book.setId(1L);

        when(bookRepository.decrementAvailableCopiesIfAvailable(1L)).thenAnswer(inv -> {
            while (true) {
                int current = dbAvailableCopies.get();
                if (current <= 0) {
                    return 0;
                }
                if (dbAvailableCopies.compareAndSet(current, current - 1)) {
                    return 1;
                }
            }
        });
        when(bookRepository.findById(1L)).thenAnswer(inv -> {
            Book snapshot = new Book("Concurrency Book", "Author", "CS", "978-0000000001", "Press", 1, dbAvailableCopies.get(), "A-1");
            snapshot.setId(1L);
            return Optional.of(snapshot);
        });

        BookService bookService = new BookService(bookRepository);
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    BookResponse res = bookService.reduceStock(1L);
                    return res.getAvailableCopies() == 0;
                } catch (IllegalStateException outOfStock) {
                    return false;
                }
            }));
        }

        ready.await();
        start.countDown();

        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get(5, TimeUnit.SECONDS)) {
                successes++;
            }
        }
        executor.shutdown();

        assertEquals(1, successes);
        assertEquals(0, dbAvailableCopies.get());
    }
}
