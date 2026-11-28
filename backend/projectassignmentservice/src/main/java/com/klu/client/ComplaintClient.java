package com.klu.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "projectcomplaintservice")
public interface ComplaintClient {

    @PutMapping("/complaints/{id}/status")
    Object updateStatus(
            @PathVariable("id") Long id,
            @RequestParam("status") String status,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role);
}
