package com.zhixing.smartlearning.live.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证 Token04 结构与官方算法一致（可被 AES/CBC/PKCS5Padding 解密回原始 JSON）。 */
class ZegoToken04ServiceTest {

    @Test
    void generateToken04ShouldBeDecryptableAndCarryPayload() throws Exception {
        long appId = 123456789L;
        String userId = "user_2";
        String secret = "0123456789abcdef0123456789abcdef";
        int effectiveSeconds = 3600;
        String payload = "{\"room_id\":\"room_abc\",\"privilege\":{\"1\":1,\"2\":1},\"stream_id_list\":null}";
        byte[] iv = "1234567890abcdef".getBytes(StandardCharsets.UTF_8);

        long before = System.currentTimeMillis() / 1000;
        ZegoToken04Service.ZegoTokenResult result =
                ZegoToken04Service.generateToken04(appId, userId, secret, effectiveSeconds, payload, iv);
        long after = System.currentTimeMillis() / 1000;

        String token = result.token();
        assertTrue(token.startsWith("04"), "Token 必须以版本前缀 04 开头");

        byte[] decoded = Base64.getDecoder().decode(token.substring(2));
        ByteBuffer buffer = ByteBuffer.wrap(decoded);
        long expire = buffer.getLong();
        assertTrue(expire >= before + effectiveSeconds && expire <= after + effectiveSeconds);
        assertEquals(expire, result.expireEpochSeconds());

        int ivLen = Short.toUnsignedInt(buffer.getShort());
        assertEquals(16, ivLen);
        byte[] tokenIv = new byte[ivLen];
        buffer.get(tokenIv);
        assertTrue(java.util.Arrays.equals(iv, tokenIv));

        int contentLen = Short.toUnsignedInt(buffer.getShort());
        byte[] encrypted = new byte[contentLen];
        buffer.get(encrypted);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE,
                new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "AES"),
                new IvParameterSpec(tokenIv));
        String json = new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);

        JsonNode node = new ObjectMapper().readTree(json);
        assertEquals(appId, node.get("app_id").asLong());
        assertEquals(userId, node.get("user_id").asText());
        assertEquals(expire, node.get("expire").asLong());
        assertEquals(payload, node.get("payload").asText());
        assertNotNull(node.get("ctime"));
        assertNotNull(node.get("nonce"));
    }
}
