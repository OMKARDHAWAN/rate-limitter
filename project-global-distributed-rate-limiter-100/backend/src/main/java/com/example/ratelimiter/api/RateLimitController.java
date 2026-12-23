package com.example.ratelimiter.api;

import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class RateLimitController {
    private final String demoKey;
    private final long capacity;
    private final double refillPerSecond;
    private static final DefaultRedisScript<Long> CHECK = new DefaultRedisScript<>(
            "local t=tonumber(redis.call('HGET',KEYS[1],'tokens') or ARGV[1]); local last=tonumber(redis.call('HGET',KEYS[1],'time') or ARGV[4]); local now=tonumber(ARGV[4]); local cap=tonumber(ARGV[1]); local rate=tonumber(ARGV[2]); local cost=tonumber(ARGV[3]); t=math.min(cap,t+math.max(0,now-last)*rate/1000); local ok=0; if t>=cost then t=t-cost; ok=1 end; redis.call('HSET',KEYS[1],'tokens',t,'time',now); redis.call('EXPIRE',KEYS[1],86400); return ok*1000000000+math.floor(t)", Long.class);
    private final StringRedisTemplate redis;
    private final LongAdder total = new LongAdder(), allowed = new LongAdder(), rejected = new LongAdder();

    public RateLimitController(StringRedisTemplate redis,
                               @Value("${demo.api-key:demo-key-change-me}") String demoKey,
                               @Value("${demo.capacity:10}") long capacity,
                               @Value("${demo.refill-per-second:1}") double refillPerSecond) {
        this.redis = redis;
        this.demoKey = demoKey;
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
    }

    @GetMapping("/health") public Map<String, String> health() { return Map.of("status", "UP"); }

    @PostMapping("/check")
    public ResponseEntity<Map<String, Object>> check(@RequestHeader(value="X-API-Key", required=false) String key,
                                                       @RequestParam(defaultValue="1") long cost) {
        if (key == null || !demoKey.equals(key)) return ResponseEntity.status(401).body(Map.of("error", "Invalid API key"));
        if (cost < 1 || cost > capacity) return ResponseEntity.badRequest().body(Map.of("error", "cost must be 1 to " + capacity));
        total.increment();
        long packed;
        try {
            Long value=redis.execute(CHECK,java.util.List.of("bucket:"+keyId(key)),Long.toString(capacity),Double.toString(refillPerSecond),Long.toString(cost),Long.toString(System.currentTimeMillis()));
            packed=value==null?0:value;
        } catch (RuntimeException unavailable) {
            return ResponseEntity.status(503).body(Map.of("error","Quota store unavailable; request not allowed"));
        }
        boolean permitted=packed/1_000_000_000L==1;
        long remaining=packed%1_000_000_000L;
        if (permitted) allowed.increment(); else rejected.increment();
        var response = ResponseEntity.status(permitted ? 200 : 429)
                .header("X-RateLimit-Limit", Long.toString(capacity))
                .header("X-RateLimit-Remaining", Long.toString(remaining));
        if (!permitted && refillPerSecond>0) response.header("Retry-After", "1");
        return response.body(Map.of("allowed", permitted, "remaining", remaining, "message", permitted ? "Request allowed" : "Rate limit exceeded"));
    }

    private String keyId(String key) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    @GetMapping("/stats") public Map<String, Long> stats() {
        return Map.of("total", total.sum(), "allowed", allowed.sum(), "rejected", rejected.sum());
    }
}
