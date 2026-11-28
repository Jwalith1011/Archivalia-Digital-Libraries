package com.elibrary.borrow.client;

import com.elibrary.borrow.dto.FineCalculateRequest;
import com.elibrary.borrow.dto.FineDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "FINE-SERVICE", configuration = BookClientAuthConfig.class)
public interface FineClient {

    @PostMapping("/fines/calculate")
    FineDTO calculateFine(@RequestBody FineCalculateRequest request);
}