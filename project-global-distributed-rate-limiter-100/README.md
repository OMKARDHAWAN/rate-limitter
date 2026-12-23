# Distributed Rate Limiter

This is a small executable prototype demonstrating API-key identification, token buckets, Redis atomic checks, request costs, and HTTP 429 responses. It is deliberately not presented as production-ready or as proof of the 100-million-requests-per-minute target.

## Start locally

Requirements: Docker and Docker Compose v2. From the repository root run:

```sh
docker compose up --build
```

Then open `http://localhost:8088`. First startup needs internet access to fetch container images and Maven dependencies. Stop with Ctrl+C. The default local demo key is `demo-key-change-me`; change it in `.env` before sharing the demo.

## Try it

The page sends requests with the demo API key. After the bucket is empty, the service returns HTTP 429 until it refills. The API can also be called directly:

```sh
curl -i -X POST 'http://localhost:8088/api/check?cost=2' -H 'X-API-Key: demo-key-change-me'
```

Endpoints: `GET /api/health`, `POST /api/check?cost=1`, and `GET /api/stats`.

Configuration: `DEMO_API_KEY`, `DEMO_CAPACITY`, and `DEMO_REFILL_PER_SECOND`. Redis connection settings use standard Spring Boot `SPRING_DATA_REDIS_*` environment variables.

## Design demonstrated

The controller identifies the configured API key. Redis stores the bucket under a SHA-256 key identifier, not the plain key. A Lua script refills, checks, and spends tokens atomically in one Redis operation. This gives one shared per-key bucket to backend replicas connected to the same Redis instance. The app fails closed with HTTP 503 if Redis is unavailable. Allowed and rejected responses include quota headers; excess requests receive HTTP 429.

## Test

With Java 21 and Maven available, run:

```sh
./backend/mvnw -f backend/pom.xml test
```

On Windows use `./backend/mvnw.cmd -f backend/pom.xml test`. The token bucket unit tests check consumption, rejection, refill, and invalid request costs. A full Redis integration test should be run with the Compose services before relying on Redis behavior.

## Limits and next design step

- The demo key is one configured key, not a full user/customer/key-management system.
- Redis is a single local container. Compose does not provide Redis failover or multi-region availability.
- Regional quotas and a global quota manager with durable fencing are not implemented. A process-local lease counter or lease expiry alone cannot safely reclaim tokens from a disconnected gateway.
- Stats are process-local and reset on restart.
- The default Compose setup is one backend container. Scaling backend replicas behind a load balancer is possible, and the Redis bucket is shared, but this setup has not been load-tested.
- No 100M requests/minute claim is made. Proving that target needs a separate multi-node, multi-region load environment and recorded results.

For a larger system, next add a durable global allocation ledger and monotonic fencing checked on every spend path, regional allocation, Redis HA, management authentication, multi-gateway failure tests, and progressively larger k6 runs. During a partition where global safety cannot be proven, strict limits should fail closed.
