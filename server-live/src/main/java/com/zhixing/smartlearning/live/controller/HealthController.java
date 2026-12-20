package com.zhixing.smartlearning.live.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 无需登录的健康检查接口。 */
@RestController
public class HealthController {

    @GetMapping("/api/v1/live/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "ok",
                "service", "SmartLearning Live API"
        );
    }
}
