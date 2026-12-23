# Global Distributed Rate Limiter
## Project approach

### Goal

Design a rate-limiting service for a large API platform. It should check requests quickly, apply different limits to users and API keys, and share a fixed global quota across India, Europe, and the USA. The design targets 100 million requests per minute, but that capacity must be proven by testing before it is claimed.

### How it works

NGINX routes incoming traffic to a healthy API gateway. Each gateway identifies the API key and loads the matching policy. A local token bucket handles fast checks. When it needs more tokens, the gateway requests a small batch from its regional quota service. Redis coordinates shared runtime state, while MySQL stores customers, users, keys, endpoint settings, and policies.

The Global Quota Manager divides a customer’s overall allowance between regions. It must use leases and fencing so an old gateway cannot spend a batch after losing authority. A lease expiring by itself is not enough to make its tokens safe to reuse.

### Key design choices

- **Token bucket:** permits short bursts while limiting sustained request rates.
- **Batch allocation:** avoids a global coordination call for every request.
- **Redis atomic operations:** prevent two concurrent operations from spending the same shared quota.
- **Local gateway buckets:** reduce request-check latency, bounded by tokens safely allocated to that gateway.
- **Fail-closed behavior for strict limits:** when quota safety cannot be confirmed, reject rather than accidentally exceed the global allowance.
- **No performance claim without measurements:** k6 tests will measure response times, errors, and throughput under stated test conditions.

### Delivery plan

1. Build the Spring Boot service and test token-bucket behavior.
2. Add Redis atomic quota operations.
3. Store customers, users, API keys, and policies in MySQL.
4. Add gateway authentication, endpoint costs, and rate-limit response headers.
5. Run multiple gateway instances behind NGINX.
6. Implement global and regional quota allocation with durable leases and fencing.
7. Test gateway, Redis, network, and regional failures.
8. Build a React dashboard for policies, users, regions, and request testing.
9. Package the local system with Docker Compose.
10. Run automated and k6 load tests; document later AWS EC2 deployment.

### How success will be checked

Unit tests will cover refill, burst capacity, costs, rejection, and concurrency. Integration tests will check Redis atomicity, policy selection, key revocation, region allocation, leases, fencing, and recovery. Docker Compose will exercise the local multi-service setup. Load tests will report achieved throughput and latency on named hardware; the 100-million-per-minute target will only be stated as achieved if those results support it.

### Scope and status

This document describes the proposed approach, not a completed deployment. AWS resources are outside the local development phase and will not be created without explicit authorization. The current repository is a starter and still needs implementation and verification of shared quota enforcement, safe fencing, security, failure handling, and the scale target.
