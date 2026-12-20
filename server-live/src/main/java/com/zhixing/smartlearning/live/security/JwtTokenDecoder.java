package com.zhixing.smartlearning.live.security;

import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * 校验认证后端（server-java）签发的 Access Token（HS256）。
 * Claims 约定：sub=userId, sid=sessionId, type=access, iss, iat, exp, jti。
 */
@Component
@RequiredArgsConstructor
public class JwtTokenDecoder {

    private static final String HMAC_ALGORITHM = "HS256";

    private final JwtProperties properties;

    public Claims decodeAccessToken(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.unauthorized(40101, "请先登录");
        }
        String secret = properties.getSecret();
        if (secret == null || secret.length() < 32) {
            throw ApiException.serverError("服务端未正确配置 JWT_SECRET_KEY");
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(key(secret))
                    .build()
                    .parseSignedClaims(token);
            if (!HMAC_ALGORITHM.equalsIgnoreCase(jws.getHeader().getAlgorithm())) {
                throw ApiException.unauthorized(40102, "无效的登录凭证");
            }
            Claims claims = jws.getPayload();
            if (!"access".equals(claims.get("type", String.class))) {
                throw ApiException.unauthorized(40102, "无效的登录凭证");
            }
            if (!properties.getIssuer().equals(claims.getIssuer())) {
                throw ApiException.unauthorized(40102, "无效的登录凭证");
            }
            if (isBlank(claims.getSubject()) || isBlank(claims.get("sid", String.class))
                    || isBlank(claims.getId()) || claims.getIssuedAt() == null
                    || claims.getExpiration() == null) {
                throw ApiException.unauthorized(40102, "无效的登录凭证");
            }
            return claims;
        } catch (ExpiredJwtException e) {
            throw ApiException.unauthorized(40103, "登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException e) {
            throw ApiException.unauthorized(40102, "无效的登录凭证");
        }
    }

    private SecretKey key(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
