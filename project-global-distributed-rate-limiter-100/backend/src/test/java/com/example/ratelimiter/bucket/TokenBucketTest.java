package com.example.ratelimiter.bucket;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TokenBucketTest {
 @Test void consumesThenRejects(){var b=new TokenBucket(2,0);assertTrue(b.consume(1).allowed());assertTrue(b.consume(1).allowed());assertFalse(b.consume(1).allowed());}
 @Test void refills(){var b=new TokenBucket(2,100);b.consume(2);try{Thread.sleep(30);}catch(InterruptedException e){Thread.currentThread().interrupt();fail(e);}assertTrue(b.consume(1).allowed());}
 @Test void validatesCost(){var b=new TokenBucket(2,1);assertThrows(IllegalArgumentException.class,()->b.consume(0));assertThrows(IllegalArgumentException.class,()->b.consume(3));}
}
