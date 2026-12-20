package com.zhixing.smartlearning.live.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 与认证后端共享的 JWT 配置（HS256）。 */
@Data
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {
    private String secret;
    private String issuer = "smartlearning";
}
