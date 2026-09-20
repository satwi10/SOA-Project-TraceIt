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

const sleep = (ms) => new Promise(r => setTimeout(r, ms));

async function run() {
  console.log('================ 1. AUTH & REGISTRATION ================');
  const userPayload = {
    username: 'e2e_user_' + Date.now(),
    email: `e2e_${Date.now()}@swift.com`,
    password: 'Password123!'
  };
  const regRes = await post('http://localhost:8080/api/auth/register', userPayload);
  console.log('Register response:', regRes.status, regRes.data);

  const loginRes = await post('http://localhost:8080/api/auth/login', {
    username: userPayload.username,
    password: userPayload.password
  });
  console.log('Login response:', loginRes.status);
  const token = JSON.parse(loginRes.data).token;
  const decoded = JSON.parse(Buffer.from(token.split('.')[1], 'base64').toString());
  console.log('Decoded Token Profile:', { userId: decoded.userId, username: decoded.username, role: decoded.role });
  const customerId = decoded.userId;

  console.log('\n================ 2. BOOK SHIPMENT ================');
  // First verify: direct call to /api/shipments without X-User-Id header rejects with 400 Bad Request
  const directRejectRes = await post('http://localhost:8082/api/shipments', {
    pickupAddress: 'Seattle Hub A1',
    deliveryAddress: 'San Francisco Bay Terminal B',
    packageDetails: 'Critical Medical Instruments'
  });
  console.log('Direct call without X-User-Id rejected status:', directRejectRes.status, directRejectRes.data);

  // Authenticated call via Gateway (which automatically injects X-User-Id) - without customerId in body!
  const bookRes = await post('http://localhost:8080/api/shipments', {
    pickupAddress: 'Seattle Hub A1',
    deliveryAddress: 'San Francisco Bay Terminal B',
    packageDetails: 'Critical Medical Instruments'
  }, token);
  console.log('Booking response via Gateway:', bookRes.status);
  const shipment = JSON.parse(bookRes.data);
  const trackingNumber = shipment.trackingNumber;
  console.log('Real SWIFT Tracking Number Generated:', trackingNumber);

  console.log('\n================ 3. LIVE TRACKING TELEMETRY (POLLING) ================');
  let currentStatus = 'BOOKED';
  let pollCount = 0;
  while (currentStatus !== 'DELIVERED' && pollCount < 20) {
    pollCount++;
    await sleep(5000); // 5s frontend polling cadence
    const trackRes = await get(`http://localhost:8080/api/tracking/${trackingNumber}`, token);
    const tracking = JSON.parse(trackRes.data);
    currentStatus = tracking.currentStatus;
    console.log(`[Poll #${pollCount} @ +${pollCount * 5}s] Status: ${tracking.currentStatus} | Checkpoint: ${tracking.currentCheckpoint} | Lat: ${tracking.currentLatitude}, Lon: ${tracking.currentLongitude} | History items: ${tracking.history?.length}`);
  }

  console.log('\n================ 4. NOTIFICATIONS AUDIT ================');
  // Test /api/notifications/my-notifications via Gateway (which injects X-User-Id)
  const notifRes = await get('http://localhost:8080/api/notifications/my-notifications', token);
  const notifs = JSON.parse(notifRes.data);
  console.log(`Retrieved ${notifs.length} notifications for Authenticated User via /my-notifications:`);
  notifs.forEach(n => {
    console.log(`- [${n.status}] (${n.channel}) [${n.createdAt}] : ${n.message}`);
  });
  console.log('\n================ WALKTHROUGH COMPLETE ================');
}

run().catch(console.error);
