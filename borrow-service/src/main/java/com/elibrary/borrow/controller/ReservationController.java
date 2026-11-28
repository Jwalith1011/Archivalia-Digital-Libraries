package com.elibrary.borrow.controller;

import com.elibrary.borrow.entity.BookReservation;
import com.elibrary.borrow.exception.ServiceUnavailableException;
import com.elibrary.borrow.security.AuthenticatedUser;
import com.elibrary.borrow.service.ReservationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/borrow/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<?> reserveBook(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }
        if (body == null || body.get("bookId") == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", "bookId is required"));
        }

        Long bookId;
        try {
            bookId = Long.valueOf(body.get("bookId").toString());
        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", "Invalid bookId format"));
        }

        try {
            BookReservation created = reservationService.reserveBook(authUser.getUserId(), bookId);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (ServiceUnavailableException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @GetMapping("/my")
    public ResponseEntity<?> getMyReservations(@AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }
        return ResponseEntity.ok(reservationService.getUserReservations(authUser.getUserId()));
    }

    @GetMapping
    public ResponseEntity<?> getAllReservations(@AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || !authUser.isPrivilegedStaff()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: Only librarians or administrators can view all reservations"));
        }
        return ResponseEntity.ok(reservationService.getAllReservations());
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancelReservation(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }
        try {
            return ResponseEntity.ok(reservationService.cancelReservation(id, authUser.getUserId(), authUser.isPrivilegedStaff()));
        } catch (AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/notify")
    public ResponseEntity<?> notifyReservation(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || !authUser.isPrivilegedStaff()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: Only librarians or administrators can manually notify reservations"));
        }
        try {
            return ResponseEntity.ok(reservationService.notifyReservationManually(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }
}
