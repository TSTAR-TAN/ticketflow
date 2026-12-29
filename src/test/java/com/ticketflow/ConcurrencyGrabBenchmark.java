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
 * Day 7 并发抢单压测小工具（无需额外安装工具，在 IDEA 直接右键 Run main() 即可模拟 100 线程同时抢单）
 *
 * 使用步骤：
 * 1. 确保 TicketFlowApplication 正在运行；
 * 2. 创建一个新的 PENDING 工单，把它的 id 填到下方 TICKET_ID；
 * 3. 登录一个 AGENT 或 ADMIN 账号，把 token 填到下方 AGENT_TOKEN；
 * 4. 右键运行本类 main()，观察结果：成功数应严格为 1，冲突数(409)应为 99！
 */
public class ConcurrencyGrabBenchmark {

    private static final String BASE_URL = "http://localhost:8080";
    private static final long TICKET_ID = 1L;          // 改成你新建的 PENDING 工单 ID
    private static final String AGENT_TOKEN = "REPLACE_WITH_YOUR_AGENT_TOKEN"; // 改成 AGENT/ADMIN 的 JWT
    private static final int THREADS = 100;

    public static void main(String[] args) throws InterruptedException {
        if ("REPLACE_WITH_YOUR_AGENT_TOKEN".equals(AGENT_TOKEN)) {
            System.err.println("请先填入真实的 TICKET_ID 和 AGENT_TOKEN 再运行！");
            return;
        }

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch readyLatch = new CountDownLatch(THREADS);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(THREADS);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        AtomicInteger otherCount = new AtomicInteger(0);
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>(THREADS));

        for (int i = 0; i < THREADS; i++) {
            pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await(); // 所有 100 个线程同时起跑，制造真实瞬时并发
                    long t0 = System.nanoTime();
                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create(BASE_URL + "/api/tickets/" + TICKET_ID + "/grab"))
                            .header("Authorization", "Bearer " + AGENT_TOKEN)
                            .POST(HttpRequest.BodyPublishers.noBody())
                            .timeout(Duration.ofSeconds(10))
                            .build();
                    HttpResponse<String> resp = client.send(request, HttpResponse.BodyHandlers.ofString());
                    long costMs = (System.nanoTime() - t0) / 1_000_000;
                    latencies.add(costMs);

                    String body = resp.body();
                    if (body.contains("\"code\":200")) {
                        successCount.incrementAndGet();
                    } else if (body.contains("\"code\":409")) {
                        conflictCount.incrementAndGet();
                    } else {
                        otherCount.incrementAndGet();
                        System.out.println("Other response: " + body);
                    }
                } catch (Exception e) {
                    otherCount.incrementAndGet();
                    System.err.println("Request error: " + e.getMessage());
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await();
        long wallStart = System.currentTimeMillis();
        startLatch.countDown();
        doneLatch.await();
        long wallCost = System.currentTimeMillis() - wallStart;
        pool.shutdown();

        Collections.sort(latencies);
        long p50 = latencies.isEmpty() ? 0 : latencies.get((int) (latencies.size() * 0.50));
        long p99 = latencies.isEmpty() ? 0 : latencies.get(Math.min(latencies.size() - 1, (int) (latencies.size() * 0.99)));

        System.out.println("========== 100 并发抢单压测结果 ==========");
        System.out.println("工单 ID      : " + TICKET_ID);
        System.out.println("总并发线程数  : " + THREADS);
        System.out.println("抢单成功(200) : " + successCount.get() + "  (预期严格为 1)");
        System.out.println("并发拦截(409) : " + conflictCount.get() + "  (预期严格为 99)");
        System.out.println("其他异常数    : " + otherCount.get() + "  (预期为 0)");
        System.out.println("总耗时        : " + wallCost + " ms");
        System.out.println("P50 / P99延迟 : " + p50 + " ms / " + p99 + " ms");
    }
}
