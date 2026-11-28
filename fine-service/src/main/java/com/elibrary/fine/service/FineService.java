package com.elibrary.fine.service;

import com.elibrary.fine.dto.FineCalculateRequest;
import com.elibrary.fine.dto.FineResponse;
import com.elibrary.fine.entity.Fine;
import com.elibrary.fine.repository.FineRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class FineService {

    private final FineRepository fineRepository;

    @Value("${fine.rate-per-day:2.00}")
    private BigDecimal ratePerDay = new BigDecimal("2.00");

    public FineService(FineRepository fineRepository) {
        this.fineRepository = fineRepository;
    }

    @Transactional
    public FineResponse calculateFine(FineCalculateRequest request) {
        // Idempotency check: prevent duplicate fines for the same borrow record
        Optional<Fine> existing = fineRepository.findByBorrowId(request.getBorrowId());
        if (existing.isPresent()) {
            return FineResponse.fromEntity(existing.get(), "Existing fine record retrieved");
        }

        int days = request.getDaysOverdue();
        if (days <= 0) {
            throw new IllegalArgumentException("Days overdue must be greater than 0 to incur a fine");
        }

        BigDecimal totalAmount = ratePerDay.multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);

        Fine fine = new Fine(
                request.getBorrowId(),
                request.getUserId(),
                days,
                totalAmount,
                "UNPAID"
        );

        Fine saved = fineRepository.save(fine);
        return FineResponse.fromEntity(saved, "Overdue fine calculated: $" + totalAmount.toPlainString() + " for " + days + " days overdue");
    }

    public List<FineResponse> getFinesByUserId(Long userId) {
        return fineRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(f -> FineResponse.fromEntity(f, null))
                .collect(Collectors.toList());
    }

    public FineResponse getFineByBorrowId(Long borrowId) {
        Fine fine = fineRepository.findByBorrowId(borrowId)
                .orElseThrow(() -> new IllegalArgumentException("No fine found for borrow record ID: " + borrowId));
        return FineResponse.fromEntity(fine, null);
    }

    @Transactional
    public FineResponse payFine(Long fineId, Long authenticatedUserId, boolean isPrivilegedStaff) {
        Fine fine = fineRepository.findById(fineId)
                .orElseThrow(() -> new IllegalArgumentException("Fine not found with ID: " + fineId));

        // Security check: only the debtor or privileged library staff can pay/clear the fine
        if (!isPrivilegedStaff && (authenticatedUserId == null || !authenticatedUserId.equals(fine.getUserId()))) {
            throw new SecurityException("Unauthorized: You can only pay fines assigned to your own account");
        }

        if ("PAID".equalsIgnoreCase(fine.getFineStatus())) {
            throw new IllegalStateException("Fine has already been paid on " + fine.getPaidDate());
        }

        fine.setFineStatus("PAID");
        fine.setPaidDate(LocalDateTime.now());

        Fine updated = fineRepository.save(fine);
        BigDecimal paidAmount = updated.getFineAmount().setScale(2, RoundingMode.HALF_UP);
        return FineResponse.fromEntity(updated, "Fine of $" + paidAmount.toPlainString() + " successfully marked as PAID");
    }

    public List<FineResponse> getAllFines() {
        return fineRepository.findAll()
                .stream()
                .map(f -> FineResponse.fromEntity(f, null))
                .collect(Collectors.toList());
    }

    public Page<FineResponse> getAllFinesPaged(Pageable pageable) {
        return fineRepository.findAll(pageable)
                .map(f -> FineResponse.fromEntity(f, null));
    }
}