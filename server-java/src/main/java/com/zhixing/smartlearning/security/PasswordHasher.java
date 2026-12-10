package com.zhixing.smartlearning.security;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 密码哈希：Argon2id，兼容原 Python argon2-cffi 生成的 PHC 字符串。
 *
 * <p>原后端使用 argon2-cffi 默认参数：m=65536 KiB, t=3, p=4, v=19, salt 16 字节, hash 32 字节。
 * Java 侧使用 BouncyCastle 纯 Java 实现，参数与编码格式完全对齐，
 * 因此已有用户的密码哈希可以直接验证。</p>
 */
public final class PasswordHasher {

    private static final String PREFIX = "$argon2id$";
    private static final int VERSION = Argon2Parameters.ARGON2_VERSION_13;
    private static final int MEMORY_KB = 65536;
    private static final int ITERATIONS = 3;
    private static final int PARALLELISM = 4;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    /** 生成 PHC 格式的 Argon2id 哈希。 */
    public static String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = argon2(password, salt, MEMORY_KB, ITERATIONS, PARALLELISM, HASH_BYTES, VERSION);
        Base64.Encoder encoder = Base64.getEncoder().withoutPadding();
        return PREFIX + "v=" + VERSION
                + "$m=" + MEMORY_KB + ",t=" + ITERATIONS + ",p=" + PARALLELISM
                + "$" + encoder.encodeToString(salt)
                + "$" + encoder.encodeToString(hash);
    }

    /** 校验密码与原 Python Argon2id 哈希是否匹配；无法解析的哈希一律返回 false。 */
    public static boolean verify(String password, String phc) {
        if (password == null || phc == null || !phc.startsWith(PREFIX)) {
            return false;
        }
        try {
            String[] parts = phc.split("\\$");
            // parts = ["", "argon2id", "v=19", "m=65536,t=3,p=4", salt, hash]
            if (parts.length < 6) {
                return false;
            }
            int version = VERSION;
            if (parts[2].startsWith("v=")) {
                version = Integer.parseInt(parts[2].substring(2));
            }
            int memory = MEMORY_KB;
            int iterations = ITERATIONS;
            int parallelism = PARALLELISM;
            for (String param : parts[3].split(",")) {
                String[] kv = param.split("=");
                if (kv.length != 2) {
                    continue;
                }
                switch (kv[0]) {
                    case "m" -> memory = Integer.parseInt(kv[1]);
                    case "t" -> iterations = Integer.parseInt(kv[1]);
                    case "p" -> parallelism = Integer.parseInt(kv[1]);
                    default -> {
                        // 其他参数（如 keyid/data）当前数据库未使用，忽略
                    }
                }
            }
            byte[] salt = base64Decode(parts[4]);
            byte[] expected = base64Decode(parts[5]);
            byte[] actual = argon2(password, salt, memory, iterations, parallelism,
                    expected.length, version);
            return MessageDigest.isEqual(expected, actual);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static byte[] argon2(String password, byte[] salt, int memoryKb, int iterations,
                                 int parallelism, int hashLength, int version) {
        Argon2Parameters parameters = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(version)
                .withSalt(salt)
                .withMemoryAsKB(memoryKb)
                .withIterations(iterations)
                .withParallelism(parallelism)
                .build();
        Argon2BytesGenerator generator = new Argon2BytesGenerator();
        generator.init(parameters);
        byte[] output = new byte[hashLength];
        generator.generateBytes(password.toCharArray(), output);
        return output;
    }

    private static byte[] base64Decode(String value) {
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            int padding = (4 - value.length() % 4) % 4;
            String padded = value + "=".repeat(padding);
            return Base64.getDecoder().decode(padded.getBytes(StandardCharsets.US_ASCII));
        }
    }
}
