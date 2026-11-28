package com.elibrary.borrow.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BorrowPolicy {

    @Value("${borrow.policy.student-loan-days:14}")
    private int studentLoanDays = 14;

    @Value("${borrow.policy.student-max-active-loans:3}")
    private int studentMaxActiveLoans = 3;

    @Value("${borrow.policy.faculty-loan-days:30}")
    private int facultyLoanDays = 30;

    @Value("${borrow.policy.faculty-max-active-loans:5}")
    private int facultyMaxActiveLoans = 5;

    @Value("${borrow.policy.researcher-loan-days:30}")
    private int researcherLoanDays = 30;

    @Value("${borrow.policy.researcher-max-active-loans:5}")
    private int researcherMaxActiveLoans = 5;

    @Value("${borrow.policy.staff-loan-days:14}")
    private int staffLoanDays = 14;

    @Value("${borrow.policy.staff-max-active-loans:5}")
    private int staffMaxActiveLoans = 5;

    @Value("${borrow.policy.max-renewals:2}")
    private int maxRenewals = 2;

    @Value("${borrow.policy.renewal-days:7}")
    private int renewalDays = 7;

    @Value("${borrow.policy.allow-overdue-renewal:false}")
    private boolean allowOverdueRenewal = false;

    @Value("${borrow.policy.due-soon-days:3}")
    private int dueSoonDays = 3;

    public int getMaxRenewals() { return maxRenewals; }
    public int getRenewalDays() { return renewalDays; }
    public boolean isAllowOverdueRenewal() { return allowOverdueRenewal; }
    public int getDueSoonDays() { return dueSoonDays; }

    public int getLoanDaysForRole(String role) {
        String normalized = normalize(role);
        return switch (normalized) {
            case "ROLE_FACULTY" -> facultyLoanDays;
            case "ROLE_RESEARCHER" -> researcherLoanDays;
            case "ROLE_LIBRARIAN", "ROLE_SUPER_ADMIN", "ROLE_ADMIN" -> staffLoanDays;
            default -> studentLoanDays;
        };
    }

    public int getMaxActiveLoansForRole(String role) {
        String normalized = normalize(role);
        return switch (normalized) {
            case "ROLE_FACULTY" -> facultyMaxActiveLoans;
            case "ROLE_RESEARCHER" -> researcherMaxActiveLoans;
            case "ROLE_LIBRARIAN", "ROLE_SUPER_ADMIN", "ROLE_ADMIN" -> staffMaxActiveLoans;
            default -> studentMaxActiveLoans;
        };
    }

    private String normalize(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_STUDENT";
        }
        String r = role.trim().toUpperCase();
        return r.startsWith("ROLE_") ? r : "ROLE_" + r;
    }
}
