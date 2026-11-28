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

function patch(url, data, token = null) {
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
      method: 'PATCH',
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
  // Verify direct call protection: direct call to downstream port rejects with 403 or port closed
  try {
    const directRejectRes = await post('http://localhost:8082/api/shipments', {
      pickupAddress: 'Seattle Hub A1',
      deliveryAddress: 'San Francisco Bay Terminal B',
      packageDetails: 'Critical Medical Instruments'
    });
    console.log('Direct call rejected status:', directRejectRes.status, directRejectRes.data);
  } catch (err) {
    console.log('Direct call protected (port unexposed externally):', err.message);
  }

  // Authenticated call via Gateway (which automatically injects X-User-Id)
  const bookRes = await post('http://localhost:8080/api/shipments', {
    pickupAddress: 'Seattle Hub A1',
    deliveryAddress: 'San Francisco Bay Terminal B',
    packageDetails: 'Critical Medical Instruments'
  }, token);
  console.log('Booking response via Gateway:', bookRes.status);
  const shipment = JSON.parse(bookRes.data);
  const trackingNumber = shipment.trackingNumber;
  console.log('Real SWIFT Tracking Number Generated:', trackingNumber);

  console.log('\n================ 3. COURIER TELEMETRY DISPATCH ================');
  // Login courier
  const courierLogin = await post('http://localhost:8080/api/auth/login', {
    username: 'ravi_courier',
    password: 'RaviDemo@2026'
  });
  const courierToken = JSON.parse(courierLogin.data).token;
  console.log('Courier authenticated successfully.');

  // Step 3a: IN_TRANSIT
  const transitRes = await patch(`http://localhost:8080/api/tracking/${trackingNumber}/update`, {
    latitude: 13.0827,
    longitude: 80.2707,
    status: 'IN_TRANSIT',
    checkpointName: 'Interstate Hub Station'
  }, courierToken);
  console.log('Courier Update -> IN_TRANSIT Status:', transitRes.status);

  // Step 3b: OUT_FOR_DELIVERY
  const outRes = await patch(`http://localhost:8080/api/tracking/${trackingNumber}/update`, {
    latitude: 13.0850,
    longitude: 80.2750,
    status: 'OUT_FOR_DELIVERY',
    checkpointName: 'Local Distribution Center'
  }, courierToken);
  console.log('Courier Update -> OUT_FOR_DELIVERY Status:', outRes.status);

  // Step 3c: DELIVERED
  const deliverRes = await patch(`http://localhost:8080/api/tracking/${trackingNumber}/update`, {
    latitude: 13.0890,
    longitude: 80.2800,
    status: 'DELIVERED',
    checkpointName: 'Customer Doorstep'
  }, courierToken);
  console.log('Courier Update -> DELIVERED Status:', deliverRes.status);

  // Step 3d: 409 Conflict Guard check
  const conflictRes = await patch(`http://localhost:8080/api/tracking/${trackingNumber}/update`, {
    latitude: 13.0900,
    longitude: 80.2810,
    status: 'IN_TRANSIT',
    checkpointName: 'Post-Delivery Error'
  }, courierToken);
  console.log('409 Conflict Guard Verification Status:', conflictRes.status, conflictRes.data);

  console.log('\n================ 4. CUSTOMER AUDIT & NOTIFICATIONS ================');
  // Verify final tracking status
  const finalTrackRes = await get(`http://localhost:8080/api/tracking/${trackingNumber}`, token);
  const finalTracking = JSON.parse(finalTrackRes.data);
  console.log(`Final Tracking: Status=${finalTracking.currentStatus} | Checkpoint=${finalTracking.currentCheckpoint} | History Events=${finalTracking.history?.length}`);

  // Test /api/notifications/my-notifications via Gateway
  const notifRes = await get('http://localhost:8080/api/notifications/my-notifications', token);
  const notifs = JSON.parse(notifRes.data);
  console.log(`Retrieved ${notifs.length} notifications for Authenticated User via /my-notifications:`);
  notifs.forEach(n => {
    console.log(`- [${n.status}] (${n.channel}) [${n.createdAt}] : ${n.message}`);
  });
  console.log('\n================ WALKTHROUGH COMPLETE ================');
}

run().catch(console.error);
