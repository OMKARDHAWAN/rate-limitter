# Global Rate Limiting System --- 100M Requests/Minute

## 1. Problem Statement

Design a globally distributed rate-limiting system that can handle **100
million API requests per minute (about 1.67 million requests per
second).

The system must: - Limit requests by user, API key, or customer. - Allow
short, controlled traffic bursts. - Protect backend services from
excessive traffic. - Work across multiple geographic regions. - Remain
available during server failures and slow networks.

## 2. Requirements

### Functional requirements

-   Authenticate requests and identify the user, API key, or customer.
-   Apply the correct rate-limit policy.
-   Allow requests within the limit and reject excess requests with HTTP
    `429 Too Many Requests`.
-   Support different limits for different users and customers.
-   Enforce both global and optional regional limits.

### Non-functional requirements

-   Handle 100M requests/minute in aggregate.
-   Keep rate-limit checks fast.
-   Scale horizontally.
-   Provide high availability and fault tolerance.
-   Keep global quota allocation within configured limits.

## 3. Capacity Estimation

-   Requests per second: `100,000,000 / 60 ≈ 1.67 million`.
-   Requests per day: `100 million × 60 × 24 = 144 billion`.
- Assume 1 million active users/API keys need rate limiting.
  Each user's rate-limit information (available tokens, last refill time, etc.) requires approximately 1 KB of memory.
  Therefore, total memory required is:
  1,000,000 × 1 KB ≈ 1 GB

These are planning estimates. Actual server counts and storage needs
must be determined through load testing, request-size measurements, and
realistic traffic patterns.

## 4. High-Level Architecture

[Architecture](image\mermaid-diagram.png)

How each part works
1. Users: Users from different countries send requests to our system.

2. Global Load Balancer: Sends each request to a healthy and nearby region.

3. Regional Load Balancer: Distributes requests between API Gateway servers in that region.

4. API Gateway: Checks the user's identity and decides whether the request should be allowed.

5. Local Token Bucket: Checks how many requests the user has left. If tokens are available, it allows the request.

6. Regional Redis Cluster: Stores and shares request limit information between servers in the same region.

7. Global Quota Manager: Divides each user's total request limit between regions. For example, if a user gets 100 requests, India may receive 40, Europe 30, and USA 30.

8. Backend Services: Process the requests that are allowed by the rate limiter.

9. Database: Stores application data such as user details, products, and orders.
Example: How a request works
Suppose a user in India sends a request:
1. The Global Load Balancer sends the request to the India region.
2. The Regional Load Balancer selects an API Gateway.
3. The Gateway checks the user's identity.
4. The Local Token Bucket checks whether the user has available tokens.
5. If tokens are available, the request is allowed and sent to the backend.
6. If no tokens are available, the system returns HTTP 429 – Too Many Requests.
7. When India needs more tokens, it requests them from the Global Quota Manager.
Important design point: The Global Quota Manager does not need to check every request. It gives regions a limited number of tokens in advance. This allows each region to check requests quickly while keeping the user's total global limit under control.

## 6. Technology Stack

We will use the following technologies to build our Global Rate Limiting System.

- Programming Language: Java 21
- Backend Framework: Spring Boot 3
- API Gateway: Spring Boot
- Rate Limiting Algorithm: Token Bucket
- Fast Storage: Redis
- Permanent Database: MySQL
- Load Balancer: NGINX
- Frontend: React + TypeScript + Vite
- UI Styling: Tailwind CSS
- Charts: Recharts
- Containerization: Docker
- Container Management: Docker Compose
- Monitoring: Prometheus
- Monitoring Dashboard: Grafana
- Logging: Grafana Loki
- Distributed Tracing: OpenTelemetry + Jaeger
- Load Testing: k6
- Cloud Platform: AWS
- Compute Servers: AWS EC2
- Managed Redis: AWS ElastiCache
- Managed Database: AWS RDS MySQL
- Global Routing and DNS: AWS Route 53
- Container Registry: AWS ECR
- CI/CD: GitHub Actions
- Build Tool: Maven

### Why are these technologies used?

- **Java and Spring Boot:** Build the main services and API Gateway.
- **Redis:** Share request-limit information between servers and perform fast token checks.
- **MySQL:** Store permanent user information and rate-limit rules.
- **NGINX:** Distribute traffic between multiple API Gateway servers.
- **Docker:** Run services in separate containers.
- **Prometheus and Grafana:** Monitor system performance.
- **AWS:** Deploy the system across India, Europe and USA.

We will develop the system locally first and then prepare it for deployment across multiple AWS regions.



## 7. Rate-Limiting Algorithm

Use the **Token Bucket algorithm**.

Each bucket has:
- Capacity: Maximum number of tokens it can hold.
- Refill rate: How quickly new tokens are added.
- Request cost: How many tokens a request uses. Usually, one.
When a request comes in, the system adds tokens based on the time passed.
- If enough tokens are available, the request is allowed and tokens are used.
- If not enough tokens are available, the request is rejected with HTTP 429 (Too Many Requests).
Why use Token Bucket?

It controls how many requests a user can make over time while still allowing a few extra requests in a short time (called a burst).

However, it does not guarantee an exact request count for every 60-second period.


## 8. Data Model

We store two types of information separately:
1. Policy settings – Database
Stores the rules that do not change often.

For example:
- User ID or API key
- Maximum number of requests allowed
- How quickly tokens are added
- Region-specific limits, if any
- Rule version
2. Current token information – Redis or Gateway memory
Stores information that changes whenever requests come in.

For example:
- Number of tokens left
- Last time tokens were added
- Token expiry details, if tokens are shared between servers
In simple words: The database stores the rules, while Redis keeps track of how many requests users have left.

## 9. Distributed Architecture

Since our system needs to handle 100 million requests per minute, we cannot depend on a single server. A single server may become overloaded or stop working.

To solve this, we use multiple servers across different regions.
- We run multiple API Gateway servers in each region to share the workload.
- A Load Balancer distributes incoming requests between these servers.
- We use Redis in each region to share request limit information.
- Each API Gateway keeps some tokens in its memory to check requests faster without contacting Redis every time.
- When multiple requests update the same token information, we make sure the same token is not used twice.
- We divide each user's total request limit between regions and servers so that the user never gets more requests than their allowed limit.
In this way, our system can handle more requests, respond faster, and continue working even if one server or region has a problem.

## 10. Global Rate Limiting

Global Rate Limiting
A user's request limit should be shared across all regions. This means the user should not get a separate full limit in every region.

For example, suppose a user is allowed to make 100 requests in total. We divide these requests between regions:
- India gets 40 requests.
- Europe gets 30 requests.
- USA gets 30 requests.
- Each region uses its own allowed requests.
- If a region runs out of requests, it can ask the Global Quota Manager for more.
- Unused requests can be given to another region only when we are sure the previous region cannot use them anymore.
- We can also set extra limits for each region. A request must follow both the user's global limit and that region's limit.
- If regions lose connection with each other, the system may temporarily stop giving out more requests. This helps prevent users from going over their global limit.
In this way, we make sure that a user cannot exceed their total request limit, even when they are using the system from different regions.

## 11. Caching Strategy

-  To make our system faster and reduce the work on Redis, we use the following approach:
- Store rate-limit rules in each API Gateway's memory and update them whenever the rules change.
- Keep token information in gateway memory so that every request does not need to contact Redis.
- Get tokens in small groups from the quota service instead of requesting them one by one.
- Use Redis to share information between servers, but do not depend on it for every request.
- Automatically remove old token information from Redis when it is no longer needed.
In this way, we reduce communication with Redis and make request checking faster.

We should choose how many tokens to give each gateway and how long those tokens remain valid based on testing. Small token groups need more frequent communication, while large groups may leave unused tokens stuck with one gateway.

## 12. Fault Tolerance

Handling Failures

Our system should continue working even if some servers or services stop working. To handle these problems, we use the following methods:

- Gateway Failure: If one API Gateway stops working, the Load Balancer sends new requests to another working Gateway.
- Regional Failure: If one region goes down, send requests to another working region, if it has enough capacity and available request limits.
- Redis Failure: Use backup Redis servers so the system can continue working if the main Redis server fails. If Redis is unavailable, we must decide whether to allow or reject requests.
- Quota Manager Failure: Gateways can continue using tokens they already received, as long as those tokens are still valid. They should not request or use the same tokens twice.
- Slow Network: Set a time limit for waiting for a response. Retry only a limited number of times instead of retrying forever.
- Database Failure: Keep database backups and copies so data can be recovered. If required data is unavailable, return a service error.

Two ways to handle Redis failure:

- Fail Open: Allow requests even if we cannot check the limit. This keeps the service running but users may exceed their allowed limit.
- Fail Closed: Reject requests if we cannot check the limit. This protects the system but may reject genuine users.

We choose between these two methods based on how important it is to protect the API from extra traffic.

## 13. Scalability


As the number of requests increases, we need to increase our system's capacity so it can handle more traffic.

- Add more API Gateway servers when traffic increases.
- Increase Redis capacity by splitting data across multiple Redis servers.
- Set up servers in different regions so users can connect to nearby servers.
- Increase backend server capacity separately so the rate limiter does not affect other services.
- If the database becomes slow, add more database copies or split data across multiple servers.
- Test the system with normal traffic, high traffic, sudden bursts of requests, and server or regional failures.

Important: 100 million requests per minute is the total traffic handled by the entire system, not by a single server or a single user.


## 14. Monitoring


We need to continuously monitor our system to make sure everything is working properly and quickly find problems when they happen.

We should monitor the following things:

- Request Traffic: How many requests are coming from each region and API.
- Allowed and Rejected Requests: How many requests are accepted and how many are rejected because the user reached their limit.
- API Gateway: How much time the Gateway takes to respond and how many errors occur.
- Token Usage: How many tokens are left, how many are given to each server, and whether any token allocation fails.
- Redis: Check its speed, memory usage, CPU usage, and whether it is working properly.
- Backend and Database: Check response time, errors, and how many connections are being used.
- Network: Check the connection speed between regions and whether requests are timing out.

Tools we can use:

- Prometheus: Collects information about system health and performance.
- Grafana: Shows this information in charts and dashboards.
- Alertmanager: Sends alerts when something goes wrong.
- Centralized Logging: Keeps system records in one place so we can find problems.
- Distributed Tracing: Helps us follow a request as it moves through different services.

In this way, we can keep track of system performance, find problems early, and fix them before they affect users.


## 15. Future Improvements

Future Improvements
In the future, we can improve our rate limiter by adding the following features:
- Dynamic Request Limits: Automatically give more request limits to regions that receive more traffic.
- Different Request Costs: Charge more tokens for APIs that need more processing power.
- Adaptive Limits: Reduce request limits when backend servers are overloaded and increase them when they are healthy.
- Better Abuse Detection: Detect users who send too many requests or behave suspiciously.
- Automatic Testing: Regularly test whether the system can handle high traffic and continue working if a region fails.
These improvements will help make our rate limiter smarter, safer, and more reliable.

## Conclusion

Our design uses multiple API Gateways in different regions, Token Buckets to control user requests, a Global Quota Manager to share request limits between regions, and Redis to store request information.

Each Gateway checks requests locally to make the process faster and reduce communication with Redis. The Global Quota Manager makes sure users do not exceed their total request limit across different regions.

We also need to test the system with high traffic and prepare for server or network failures.

This design helps our system handle 100 million requests per minute while keeping request limits under control and providing a reliable service