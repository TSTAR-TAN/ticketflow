package com.ticketflow;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 工单详情缓存读压测：对比首次冷读（查 MySQL + 回填 Redis）与 500 并发请求走 Redis 缓存的延迟与 QPS。
 */
public class CacheReadBenchmark {

    private static final String BASE_URL = "http://localhost:8080";
    private static final long TICKET_ID = 1L;
    private static final String TOKEN = "REPLACE_WITH_YOUR_TOKEN";
    private static final int THREADS = 20;
    private static final int REQUESTS_PER_THREAD = 25;

    public static void main(String[] args) throws Exception {
        if (TOKEN.isBlank() || "REPLACE_WITH_YOUR_TOKEN".equals(TOKEN)) {
            System.err.println("请先填入真实的 TICKET_ID 和 TOKEN 再运行！");
            return;
        }

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/tickets/" + TICKET_ID))
                .header("Authorization", "Bearer " + TOKEN)
                .GET()
                .timeout(Duration.ofSeconds(10))
                .build();

        // 1. 首次冷读（查库并回填缓存）
        long coldStart = System.nanoTime();
        HttpResponse<String> coldResp = client.send(req, HttpResponse.BodyHandlers.ofString());
        long coldMs = (System.nanoTime() - coldStart) / 1_000_000;
        if (!coldResp.body().contains("\"code\":200")) {
            System.err.println("冷读失败，请检查 ID 或 Token：" + coldResp.body());
            return;
        }

        // 2. 并发 500 次命中缓存压测
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch latch = new CountDownLatch(THREADS);
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>(THREADS * REQUESTS_PER_THREAD));
        AtomicInteger okCount = new AtomicInteger(0);

        long wallStart = System.nanoTime();
        for (int i = 0; i < THREADS; i++) {
            pool.submit(() -> {
                try {
                    for (int j = 0; j < REQUESTS_PER_THREAD; j++) {
                        long t0 = System.nanoTime();
                        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
                        long costMs = (System.nanoTime() - t0) / 1_000_000;
                        latencies.add(costMs);
                        if (resp.body().contains("\"code\":200")) {
                            okCount.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    System.err.println("Error: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
        long wallMs = (System.nanoTime() - wallStart) / 1_000_000;
        pool.shutdown();

        Collections.sort(latencies);
        int total = latencies.size();
        double avg = latencies.stream().mapToLong(Long::longValue).average().orElse(0);
        long p50 = latencies.get((int) (total * 0.50));
        long p99 = latencies.get(Math.min(total - 1, (int) (total * 0.99)));
        double qps = wallMs == 0 ? 0 : (okCount.get() * 1000.0 / wallMs);

        System.out.println("========== 工单详情缓存读压测结果 ==========");
        System.out.println("首次冷读(DB+回填): " + coldMs + " ms");
        System.out.println("总请求数 / 成功数 : " + total + " / " + okCount.get());
        System.out.println("总耗时 / QPS     : " + wallMs + " ms / " + String.format("%.1f", qps) + " req/s");
        System.out.println("Avg / P50 / P99  : " + String.format("%.1f", avg) + " ms / " + p50 + " ms / " + p99 + " ms");
    }
}
