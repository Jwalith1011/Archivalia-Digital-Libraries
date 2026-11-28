package com.elibrary.borrow.client;

import com.elibrary.borrow.dto.BookDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

@FeignClient(name = "BOOK-SERVICE", configuration = BookClientAuthConfig.class)
public interface BookClient {

    @GetMapping("/books/{id}")
    BookDTO getBookById(@PathVariable("id") Long id);

    @PutMapping("/books/{id}/reduce-stock")
    BookDTO reduceStock(@PathVariable("id") Long id);

    @PutMapping("/books/{id}/restore-stock")
    BookDTO restoreStock(@PathVariable("id") Long id);
}