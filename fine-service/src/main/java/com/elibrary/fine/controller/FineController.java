package com.elibrary.fine.controller;

import com.elibrary.fine.dto.FineCalculateRequest;
import com.elibrary.fine.dto.FineResponse;
import com.elibrary.fine.security.AuthenticatedUser;
import com.elibrary.fine.service.FineService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/fines")
public class FineController {

    private final FineService fineService;

    public FineController(FineService fineService) {
        this.fineService = fineService;
    }

    @PostMapping("/calculate")
    public ResponseEntity<?> calculateFine(@Valid @RequestBody FineCalculateRequest request) {
        try {
            FineResponse response = fineService.calculateFine(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (DataIntegrityViolationException e) {
            throw e;
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Collections.singletonMap("error", "Error calculating fine: " + e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getFinesByUserId(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthenticatedUser authUser) {

        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }

        if (!authUser.isPrivilegedStaff() && !authUser.getUserId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: You cannot view fines of another user"));
        }

        List<FineResponse> list = fineService.getFinesByUserId(userId);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/borrow/{borrowId}")
    public ResponseEntity<?> getFineByBorrowId(@PathVariable Long borrowId) {
        try {
            FineResponse response = fineService.getFineByBorrowId(borrowId);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @PutMapping("/{fineId}/pay")
    public ResponseEntity<?> payFine(
            @PathVariable Long fineId,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }

        try {
            FineResponse response = fineService.payFine(fineId, authUser.getUserId(), authUser.isPrivilegedStaff());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Collections.singletonMap("error", "Error processing fine payment: " + e.getMessage()));
        }
    }

    @GetMapping("/all")
    public ResponseEntity<?> getAllFines(@AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || !authUser.isPrivilegedStaff()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: Only librarians or administrators can view all fines"));
        }

        return ResponseEntity.ok(fineService.getAllFines());
    }

    @GetMapping("/all/paged")
    public ResponseEntity<?> getAllFinesPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || !authUser.isPrivilegedStaff()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", "Access denied: Only librarians or administrators can view all fines"));
        }

        return ResponseEntity.ok(fineService.getAllFinesPaged(
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.DESC, "createdAt"))));
    }
}