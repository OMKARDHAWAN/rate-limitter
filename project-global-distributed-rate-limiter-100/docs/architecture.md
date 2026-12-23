# Simple architecture notes

NGINX sends requests to gateway instances. A gateway checks a local token bucket to avoid a shared-store call for every request. Redis is intended for atomic shared quota state and bounded batch grants. MySQL stores long-lived customers, users, API keys, endpoint settings, and policies. The React app calls the backend management APIs.

The current quota lease sample is not a complete fencing protocol: its fence is process-local and cannot prove that a disconnected gateway stopped spending. Never recycle an expired lease based on time alone. The sample is scaffolding and must be replaced with a durable, monotonic fencing and revocation design before claiming strict global limits.

Fail-closed means reject when safe quota cannot be checked; fail-open means allow, which can exceed a limit. Strict quota deployments should fail closed when coordination is unavailable.
