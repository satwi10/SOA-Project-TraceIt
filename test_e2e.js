const http = require('http');

function post(url, data, token = null) {
  return new Promise((resolve, reject) => {
    const u = new URL(url);
    const postData = JSON.stringify(data);
    const headers = {
      'Content-Type': 'application/json',
      'Content-Length': Buffer.byteLength(postData)
    };
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    const req = http.request({
      hostname: u.hostname,
      port: u.port,
      path: u.pathname,
      method: 'POST',
      headers
    }, (res) => {
      let body = '';
      res.on('data', chunk => body += chunk);
      res.on('end', () => resolve({ status: res.statusCode, data: body }));
    });
    req.on('error', reject);
    req.write(postData);
    req.end();
  });
}

function get(url, token = null) {
  return new Promise((resolve, reject) => {
    const u = new URL(url);
    const headers = {};
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    const req = http.request({
      hostname: u.hostname,
      port: u.port,
      path: u.pathname,
      method: 'GET',
      headers
    }, (res) => {
      let body = '';
      res.on('data', chunk => body += chunk);
      res.on('end', () => resolve({ status: res.statusCode, data: body }));
    });
    req.on('error', reject);
    req.end();
  });
}

async function run() {
  console.log('--- 1. Register ---');
  const userPayload = {
    username: 'alice_live_' + Date.now(),
    email: `alice_${Date.now()}@swift.com`,
    password: 'Password123!'
  };
  const regRes = await post('http://localhost:8080/api/auth/register', userPayload);
  console.log('Register Response:', regRes.status, regRes.data);

  console.log('\n--- 2. Login ---');
  const loginRes = await post('http://localhost:8080/api/auth/login', {
    username: userPayload.username,
    password: userPayload.password
  });
  console.log('Login Response:', loginRes.status, loginRes.data);
  const authData = JSON.parse(loginRes.data);
  const token = authData.token;

  // Decode JWT payload
  const tokenPayload = JSON.parse(Buffer.from(token.split('.')[1], 'base64').toString());
  console.log('Decoded Token Payload:', tokenPayload);
  const customerId = tokenPayload.userId;

  console.log('\n--- 3. Book Shipment ---');
  const bookRes = await post('http://localhost:8080/api/shipments', {
    customerId: customerId,
    pickupAddress: '123 Tech Park, Seattle, WA',
    deliveryAddress: '456 Market St, San Francisco, CA',
    packageDetails: 'Electronics & Sensors'
  }, token);
  console.log('Book Shipment Response:', bookRes.status, bookRes.data);
  const shipment = JSON.parse(bookRes.data);
  const trackingNumber = shipment.trackingNumber;
  console.log('Generated Tracking Number:', trackingNumber);

  console.log('\n--- 4. Initial Tracking Check ---');
  const trackRes1 = await get(`http://localhost:8080/api/tracking/${trackingNumber}`, token);
  console.log('Tracking Status:', trackRes1.status, trackRes1.data);

  console.log('\n--- 5. Initial Notification Check ---');
  const notifRes1 = await get(`http://localhost:8080/api/notifications/customer/${customerId}`, token);
  console.log('Notifications:', notifRes1.status, notifRes1.data);
}

run().catch(console.error);
