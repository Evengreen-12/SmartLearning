package com.zhixing.smartlearning.security;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.exception.ApiException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;

/**
 * Access Token（JWT）签发与校验。
 *
 * <p>Claims 与原 FastAPI 实现一致：sub=userId, sid=sessionId, type=access, iss, iat, exp, jti。
 * 因此迁移期间原后端签发的 Access Token 仍可使用（只要密钥与会话记录一致）。</p>
 */
public final class TokenService {

    private static final String HMAC_ALGORITHM = "HS256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private TokenService() {
    }

    public static String createAccessToken(long userId, long sessionId) {
        AppConfig config = AppConfig.get();
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("sid", String.valueOf(sessionId))
                .claim("type", "access")
                .issuer(config.jwtIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(config.accessTokenExpireMinutes(), ChronoUnit.MINUTES)))
                .id(randomJti())
                .signWith(key(config), Jwts.SIG.HS256)
                .compact();
    }

    /** 校验并返回 Claims；无效返回 40102，过期返回 40103。 */
    public static Claims decodeAccessToken(String token) {
        AppConfig config = AppConfig.get();
        if (token == null || token.isBlank()) {
            throw ApiException.invalidToken();
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(key(config))
                    .build()
                    .parseSignedClaims(token);

            // 显式限制签名算法，只接受 HS256
            if (!HMAC_ALGORITHM.equalsIgnoreCase(jws.getHeader().getAlgorithm())) {
                throw ApiException.invalidToken();
            }
            Claims claims = jws.getPayload();
            if (!"access".equals(claims.get("type", String.class))) {
                throw ApiException.invalidToken();
            }
            if (!config.jwtIssuer().equals(claims.getIssuer())) {
                throw ApiException.invalidToken();
            }
            if (isBlank(claims.getSubject()) || isBlank(claims.get("sid", String.class))
                    || isBlank(claims.getId()) || claims.getIssuedAt() == null
                    || claims.getExpiration() == null) {
                throw ApiException.invalidToken();
            }
            return claims;
        } catch (ExpiredJwtException e) {
            throw ApiException.tokenExpired();
        } catch (JwtException | IllegalArgumentException e) {
            throw ApiException.invalidToken();
        }
    }

    private static SecretKey key(AppConfig config) {
        return Keys.hmacShaKeyFor(config.jwtSecret().getBytes(StandardCharsets.UTF_8));
    }

    private static String randomJti() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}


