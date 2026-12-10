package com.zhixing.smartlearning;

import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.service.VerificationService;
import com.zhixing.smartlearning.support.ApiTestBase;
import com.zhixing.smartlearning.util.TimeUtil;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 并发消费同一个验证码：必须只有一个请求成功，其余返回「验证码已使用」。
 */
public class VerificationConcurrencyTest extends ApiTestBase {

    @Test
    void concurrentConsumeOnlyOneSucceeds() throws Exception {
        String email = "concurrent@example.com";
        String code = "777777";
        insertCode(email, "reset_password", code, "sent",
                TimeUtil.utcNow().plusMinutes(5), null, 0);

        VerificationService service = ServiceFactory.verificationService();
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        Tx.inTransaction(connection -> {
                            service.consumeCode(connection, email, "reset_password", code);
                            return null;
                        });
                        return true;
                    } catch (ApiException e) {
                        return false;
                    }
                }));
            }
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();

            int success = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(30, TimeUnit.SECONDS)) {
                    success++;
                }
            }
            assertEquals(1, success, "同一个验证码只允许成功消费一次");
        } finally {
            pool.shutdownNow();
        }
    }
}
