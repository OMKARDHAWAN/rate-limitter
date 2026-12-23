# k6 scenarios

`basic.js` is a small smoke scenario. Install k6 separately, create a customer, user, policy, and API key through the API, then run it with `API_KEY=... k6 run basic.js` from this directory. This test does not prove the 100-million-requests-per-minute target.
