package com.zhixing.smartlearning;

import com.zhixing.smartlearning.security.PasswordHasher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 密码哈希兼容性测试。
 *
 * <p>固定哈希由原 Python argon2-cffi（默认参数 m=65536,t=3,p=4）真实生成，
 * 用于证明 Java 侧可以直接校验已有用户的历史密码哈希。</p>
 */
public class PasswordHasherCompatibilityTest {

    /** 明文为 ExamplePassword123，由 Python argon2-cffi 21.3.0 生成。 */
    private static final String PYTHON_HASH =
            "$argon2id$v=19$m=65536,t=3,p=4$TMplp5h1WuPx1YoGv2csnQ$"
                    + "f4dmXRAOGvcwndlNqlg4iBIpW1zGbd6Vf2hzvG2+IMo";

    @Test
    void verifiesPythonGeneratedArgon2idHash() {
        assertTrue(PasswordHasher.verify("ExamplePassword123", PYTHON_HASH));
    }

    @Test
    void rejectsWrongPasswordForPythonHash() {
        assertFalse(PasswordHasher.verify("WrongPassword123", PYTHON_HASH));
    }

    @Test
    void javaHashUsesSamePhcFormatAndVerifies() {
        String hash = PasswordHasher.hash("ExamplePassword123");
        assertTrue(hash.startsWith("$argon2id$v=19$m=65536,t=3,p=4$"));
        assertTrue(PasswordHasher.verify("ExamplePassword123", hash));
        assertFalse(PasswordHasher.verify("AnotherPassword123", hash));
    }

    @Test
    void malformedOrLegacyHashesAreRejected() {
        assertFalse(PasswordHasher.verify("ExamplePassword123", ""));
        assertFalse(PasswordHasher.verify("ExamplePassword123", null));
        assertFalse(PasswordHasher.verify("ExamplePassword123", "plain-text"));
        assertFalse(PasswordHasher.verify("ExamplePassword123",
                "$2b$12$abcdefghijklmnopqrstuv"));
    }
}
