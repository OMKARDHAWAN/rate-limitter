import http from 'k6/http';
import { check, sleep } from 'k6';
export const options = { vus: 20, duration: '30s' };
export default function () {
  const response = http.post(`${__ENV.BASE_URL || 'http://localhost:8088'}/api/test-request`, null, { headers: { 'X-API-Key': __ENV.API_KEY || 'replace-me' } });
  check(response, { 'request received a rate-limit response': r => r.status === 200 || r.status === 401 || r.status === 429 });
  sleep(0.1);
}
