package com.klu.client;

import java.util.List;
import java.util.Map;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "projectauthservice")
public interface UserClient {
    @GetMapping("/user/admin")
    List<Map<String, Object>> getAdmins(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role);
}
