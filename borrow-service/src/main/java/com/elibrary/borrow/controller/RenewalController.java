package com.elibrary.borrow.controller;

import com.elibrary.borrow.dto.BorrowResponse;
import com.elibrary.borrow.security.AuthenticatedUser;
import com.elibrary.borrow.service.LoanRenewalService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;

@RestController
@RequestMapping("/borrow")
public class RenewalController {

    private final LoanRenewalService loanRenewalService;

    public RenewalController(LoanRenewalService loanRenewalService) {
        this.loanRenewalService = loanRenewalService;
    }

    @PostMapping("/renew/{borrowId}")
    public ResponseEntity<?> renewLoan(
            @PathVariable Long borrowId,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }
        try {
            BorrowResponse response = loanRenewalService.renewLoan(borrowId, authUser.getUserId(), authUser.isPrivilegedStaff());
            return ResponseEntity.ok(response);
        } catch (AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (LoanRenewalService.RenewalConflictException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Collections.singletonMap("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }
}
