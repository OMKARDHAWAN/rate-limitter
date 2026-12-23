# Local run and API flow

1. Copy `.env.example` to `.env`, then replace both local passwords.
2. Run `docker compose up --build` from the repository root.
3. Open `http://localhost:8088`.
4. Create a customer: `POST /api/customers` with `{"name":"Example"}`.
5. Create a user: `POST /api/users` with `{"name":"Asha","customerId":1}`.
6. Create a policy: `POST /api/policies` with `{"name":"Starter","capacity":10,"refillPerSecond":1}`.
7. Create a key: `POST /api/users/1/keys?policyId=1`, then use the returned key with `POST /api/test-request` and header `X-API-Key`.

The sample management API is open for local learning and must be protected before any shared or public deployment. Current request buckets are in gateway memory, so multiple gateway instances do not yet enforce one shared user limit. This is intentional scaffolding, not completed global behavior.
