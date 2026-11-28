package com.elibrary.borrow.contract;

import com.elibrary.borrow.dto.BookDTO;
import com.elibrary.borrow.dto.FineCalculateRequest;
import com.elibrary.borrow.dto.FineDTO;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Consumer-side API contract tests verifying that borrow-service DTOs match
 * the exact JSON schemas produced/consumed by book-service and fine-service.
 */
class ServiceApiContractTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    @Test
    void bookResponseContract_deserializesIntoBorrowBookDTO() throws Exception {
        String bookServicePayload = """
                {
                  "id": 10,
                  "title": "Operating System Concepts",
                  "author": "Abraham Silberschatz",
                  "category": "Computer Science",
                  "isbn": "978-1119800361",
                  "publisher": "Wiley",
                  "totalCopies": 5,
                  "availableCopies": 4,
                  "shelfLocation": "CS-101",
                  "available": true,
                  "createdAt": "2026-11-28T10:15:30"
                }
                """;

        BookDTO dto = objectMapper.readValue(bookServicePayload, BookDTO.class);
        assertEquals(10L, dto.getId());
        assertEquals("Operating System Concepts", dto.getTitle());
        assertEquals(5, dto.getTotalCopies());
        assertEquals(4, dto.getAvailableCopies());
    }

    @Test
    void fineCalculateRequestAndResponseContract_matchesFineServiceSchema() throws Exception {
        FineCalculateRequest req = new FineCalculateRequest(19L, 7L, 5);
        String json = objectMapper.writeValueAsString(req);
        JsonNode node = objectMapper.readTree(json);

        assertEquals(19L, node.get("borrowId").asLong());
        assertEquals(7L, node.get("userId").asLong());
        assertEquals(5, node.get("daysOverdue").asInt());

        String fineServicePayload = """
                {
                  "id": 1,
                  "borrowId": 19,
                  "userId": 7,
                  "daysOverdue": 5,
                  "fineAmount": 10.00,
                  "fineStatus": "UNPAID",
                  "paidDate": null,
                  "createdAt": "2026-11-28T11:00:00",
                  "message": "Fine calculated"
                }
                """;

        FineDTO fineDto = objectMapper.readValue(fineServicePayload, FineDTO.class);
        assertEquals(1L, fineDto.getId());
        assertEquals(19L, fineDto.getBorrowId());
        assertEquals(7L, fineDto.getUserId());
        assertEquals(5, fineDto.getDaysOverdue());
        assertEquals(10.0, fineDto.getFineAmount(), 0.001);
        assertEquals("UNPAID", fineDto.getFineStatus());
    }
}
