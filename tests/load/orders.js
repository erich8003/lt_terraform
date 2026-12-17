// Prueba de carga k6: login y creación de órdenes con carga creciente (dispara el HPA de Order).
// Uso: k6 run -e BASE_URL=https://localhost:8443 -e ADMIN_PASSWORD=... tests/load/orders.js
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'https://localhost:8443';
export const options = {
  insecureSkipTLSVerify: true,
  stages: [
    { duration: '30s', target: 20 },
    { duration: '3m', target: 80 },
    { duration: '1m', target: 0 },
  ],
  thresholds: { http_req_failed: ['rate<0.05'] },
};
const json = { headers: { 'Content-Type': 'application/json' } };

export function setup() {
  const email = `carga${Date.now()}@lt.local`;
  const pw = 'Clave-segura-123';
  http.post(`${BASE}/auth/register`, JSON.stringify({ email, password: pw, full_name: 'Carga' }), json);
  const user = http.post(`${BASE}/auth/login`, JSON.stringify({ email, password: pw }), json).json('access_token');
  const admin = http.post(`${BASE}/auth/login`, JSON.stringify({ email: 'admin@lt.local', password: __ENV.ADMIN_PASSWORD }), json).json('access_token');
  const prod = http.post(`${BASE}/products`, JSON.stringify({ name: `Carga ${email}`, price: 5, stock: 100000 }),
    { headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${admin}` } }).json('id');
  return { token: user, product: prod };
}

export default function (d) {
  const h = { headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${d.token}` } };
  const r = http.post(`${BASE}/orders`, JSON.stringify({ items: [{ product_id: d.product, quantity: 1 }] }), h);
  check(r, { 'orden aceptada (202)': (x) => x.status === 202 });
  check(http.get(`${BASE}/products`, h), { 'catálogo (200)': (x) => x.status === 200 });
  sleep(0.2);
}
