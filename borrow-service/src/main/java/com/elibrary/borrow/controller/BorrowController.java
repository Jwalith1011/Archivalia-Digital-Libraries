package com.elibrary.borrow.controller;

import com.elibrary.borrow.dto.BorrowResponse;
import com.elibrary.borrow.dto.CheckoutRequest;
import com.elibrary.borrow.exception.ServiceUnavailableException;
import com.elibrary.borrow.security.AuthenticatedUser;
import com.elibrary.borrow.service.BorrowService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/borrow")
public class BorrowController {

    private final BorrowService borrowService;

    public BorrowController(BorrowService borrowService) {
        this.borrowService = borrowService;
    }

    @PostMapping("/checkout")
    public ResponseEntity<?> checkout(
            @Valid @RequestBody CheckoutRequest request,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }

        try {
            Long targetUserId = (authUser.isPrivilegedStaff() && request.getUserId() != null)
                    ? request.getUserId()
                    : authUser.getUserId();
            String effectiveRole = (authUser.isPrivilegedStaff() && request.getUserId() != null && !request.getUserId().equals(authUser.getUserId()))
                    ? "ROLE_STUDENT"
                    : authUser.getRole();

            BorrowResponse response = borrowService.checkout(targetUserId, request.getBookId(), effectiveRole);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (ServiceUnavailableException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Collections.singletonMap("error", "Error during checkout: " + e.getMessage()));
        }
    }

    @PostMapping("/return/{borrowId}")
    public ResponseEntity<?> returnBook(
            @PathVariable Long borrowId,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }

        try {
            BorrowResponse response = borrowService.returnBook(borrowId, authUser.getUserId(), authUser.isPrivilegedStaff());
            return ResponseEntity.ok(response);
        } catch (ServiceUnavailableException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Collections.singletonMap("error", "Error during return: " + e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getUserHistory(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }

        if (!authUser.isPrivilegedStaff() && !authUser.getUserId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: You cannot view loan history of another user"));
        }

        return ResponseEntity.ok(borrowService.getUserHistory(userId));
    }

    @GetMapping("/active")
    public ResponseEntity<?> getActiveBorrowings(@AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || !authUser.isPrivilegedStaff()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: Only librarians or administrators can view system-wide active borrowings"));
        }

        return ResponseEntity.ok(borrowService.getActiveBorrowings());
    }

    @GetMapping("/active/paged")
    public ResponseEntity<?> getActiveBorrowingsPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || !authUser.isPrivilegedStaff()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: Only librarians or administrators can view system-wide active borrowings"));
        }

        Page<BorrowResponse> result = borrowService.getActiveBorrowingsPaged(
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.ASC, "dueDate")));
        return ResponseEntity.ok(result);
    }
}