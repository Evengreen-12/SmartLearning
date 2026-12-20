package com.zhixing.smartlearning.live.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.config.ZegoProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * ZEGO Express Token04 生成（实现官方 zego_server_assistant TokenServerAssistant.generateToken04 算法）。
 *
 * <p>Token 结构：前缀 "04" + Base64( expireTime[8字节大端] + ivLen[2字节] + iv[16字节] + 密文长度[2字节] + AES-CBC-PKCS5Padding密文 )。</p>
 * <p>加密明文 JSON：app_id、user_id、ctime、expire、nonce、payload。</p>
 */
@Service
@RequiredArgsConstructor
public class ZegoToken04Service {

    private static final String VERSION_FLAG = "04";
    private static final int IV_LENGTH = 16;
    private static final String TRANSFORMATION = "AES/CBC/PKCS5Padding";

    private final ZegoProperties zegoProperties;
    private final ObjectMapper objectMapper;

    /** 使用配置中的 AppID / ServerSecret 生成 Token04。 */
    public ZegoTokenResult generateToken(String userId, int effectiveTimeInSeconds, String payloadJson) {
        long appId = zegoProperties.getAppId();
        String secret = zegoProperties.getServerSecret();
        if (appId <= 0) {
            throw ApiException.serverError("服务端未配置 ZEGO_APP_ID");
        }
        if (secret == null || secret.length() != 32) {
            throw ApiException.serverError("服务端未正确配置 ZEGO_SERVER_SECRET（必须为 32 位字符）");
        }
        byte[] iv = new byte[IV_LENGTH];
        new SecureRandom().nextBytes(iv);
        return generateToken04(appId, userId, secret, effectiveTimeInSeconds, payloadJson, iv);
    }

    /**
     * 官方 Token04 算法实现（支持传入固定 IV 便于单元测试）。
     * 注意：生产环境必须使用随机 IV。
     */
    public static ZegoTokenResult generateToken04(
            long appId,
            String userId,
            String secret,
            int effectiveTimeInSeconds,
            String payloadJson,
            byte[] iv
    ) {
        if (appId <= 0) {
            throw new IllegalArgumentException("illegal appId");
        }
        if (userId == null || userId.isBlank() || userId.length() > 64) {
            throw new IllegalArgumentException("illegal userId");
        }
        if (secret == null || secret.length() != 32) {
            throw new IllegalArgumentException("illegal secret: must be 32 characters");
        }
        if (effectiveTimeInSeconds <= 0) {
            throw new IllegalArgumentException("effectiveTimeInSeconds must > 0");
        }
        if (iv == null || iv.length != IV_LENGTH) {
            throw new IllegalArgumentException("iv must be 16 bytes");
        }
        try {
            long nowSeconds = System.currentTimeMillis() / 1000;
            long expireSeconds = nowSeconds + effectiveTimeInSeconds;

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("app_id", appId);
            body.put("user_id", userId);
            body.put("ctime", nowSeconds);
            body.put("expire", expireSeconds);
            body.put("nonce", ThreadLocalRandom.current().nextInt());
            body.put("payload", payloadJson);
            String content = new ObjectMapper().writeValueAsString(body);

            byte[] encrypted = encrypt(
                    content.getBytes(StandardCharsets.UTF_8),
                    secret.getBytes(StandardCharsets.UTF_8),
                    iv
            );

            ByteBuffer buffer = ByteBuffer.allocate(encrypted.length + IV_LENGTH + 12)
                    .order(ByteOrder.BIG_ENDIAN);
            buffer.putLong(expireSeconds);
            packBytes(iv, buffer);
            packBytes(encrypted, buffer);

            String token = VERSION_FLAG + Base64.getEncoder().encodeToString(buffer.array());
            return new ZegoTokenResult(token, expireSeconds);
        } catch (Exception e) {
            throw ApiException.serverError("生成 ZEGO Token 失败：" + e.getMessage());
        }
    }

    private static byte[] encrypt(byte[] content, byte[] secretKey, byte[] iv) throws Exception {
        if (secretKey.length != 32) {
            throw new IllegalArgumentException("secret key's length must be 32 bytes");
        }
        if (iv.length != IV_LENGTH) {
            throw new IllegalArgumentException("ivBytes's length must be 16 bytes");
        }
        SecretKeySpec keySpec = new SecretKeySpec(secretKey, "AES");
        IvParameterSpec ivSpec = new IvParameterSpec(iv);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec);
        return cipher.doFinal(content);
    }

    private static void packBytes(byte[] data, ByteBuffer target) {
        target.putShort((short) data.length);
        target.put(data);
    }

    public record ZegoTokenResult(String token, long expireEpochSeconds) {
    }
}
