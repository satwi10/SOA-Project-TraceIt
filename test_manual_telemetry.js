const http = require('http');

function request(options, data = null) {
  return new Promise((resolve, reject) => {
    const req = http.request(options, (res) => {
      let body = '';
      res.on('data', (chunk) => (body += chunk));
      res.on('end', () => {
        let parsed;
        try {
          parsed = JSON.parse(body);
        } catch {
          parsed = body;
        }
        resolve({ status: res.statusCode, data: parsed, headers: res.headers });
      });
    });
    req.on('error', reject);
    if (data) {
      req.write(typeof data === 'string' ? data : JSON.stringify(data));
    }
    req.end();
  });
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function run() {
  const ts = Date.now();
  console.log('=== STARTING MANUAL TELEMETRY VERIFICATION ===\n');

  // 1. Register & Login Customer
  const custUsername = `cust_${ts}`;
  const custEmail = `cust_${ts}@test.com`;
  console.log(`1. Registering customer: ${custUsername}`);
  await request({
    hostname: 'localhost',
    port: 8080,
    path: '/api/auth/register',
    method: 'POST',
    headers: { 'Content-Type': 'application/json' }
  }, {
    username: custUsername,
    email: custEmail,
    password: 'password123',
    role: 'ROLE_CUSTOMER'
  });

  const custLogin = await request({
    hostname: 'localhost',
    port: 8080,
    path: '/api/auth/login',
    method: 'POST',
    headers: { 'Content-Type': 'application/json' }
  }, {
    username: custUsername,
    password: 'password123'
  });

  const custToken = custLogin.data.token;
  console.log('✓ Customer logged in successfully.\n');

  // 2. Register & Login Courier
  const courierUsername = `courier_${ts}`;
  const courierEmail = `courier_${ts}@test.com`;
  console.log(`2. Registering courier: ${courierUsername}`);
  await request({
    hostname: 'localhost',
    port: 8080,
    path: '/api/auth/register',
    method: 'POST',
    headers: { 'Content-Type': 'application/json' }
  }, {
    username: courierUsername,
    email: courierEmail,
    password: 'password123',
    role: 'ROLE_COURIER'
  });

  const courierLogin = await request({
    hostname: 'localhost',
    port: 8080,
    path: '/api/auth/login',
    method: 'POST',
    headers: { 'Content-Type': 'application/json' }
  }, {
    username: courierUsername,
    password: 'password123'
  });

  const courierToken = courierLogin.data.token;
  console.log('✓ Courier logged in successfully.\n');

  // 3. Book a shipment
  console.log('3. Booking a new shipment...');
  const bookRes = await request({
    hostname: 'localhost',
    port: 8080,
    path: '/api/shipments',
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${custToken}`
    }
  }, {
    pickupAddress: 'Seattle Origin Terminal',
    deliveryAddress: 'Boston Metro Port',
    packageDetails: 'Critical Medical Cargo - 2.5kg'
  });

  const trackingNumber = bookRes.data.trackingNumber;
  console.log(`✓ Shipment booked! Waybill: ${trackingNumber}`);
  console.log(`Initial Status: ${bookRes.data.status}\n`);

  // 4. Verify initial tracking record
  await sleep(1500);
  const initialTracking = await request({
    hostname: 'localhost',
    port: 8080,
    path: `/api/tracking/${trackingNumber}`,
    method: 'GET',
    headers: { Authorization: `Bearer ${custToken}` }
  });

  console.log('4. Initial Telemetry Snapshot: HTTP', initialTracking.status, initialTracking.data);
  if (initialTracking.status !== 200 || !initialTracking.data || !initialTracking.data.history) {
    throw new Error(`Initial tracking fetch failed: status=${initialTracking.status}, data=${JSON.stringify(initialTracking.data)}`);
  }
  console.log(`   Status: ${initialTracking.data.currentStatus}`);
  console.log(`   Checkpoint: ${initialTracking.data.currentCheckpoint}`);
  console.log(`   History Count: ${initialTracking.data.history.length}`);
  if (initialTracking.data.currentStatus !== 'BOOKED' || initialTracking.data.history.length !== 1) {
    throw new Error('Initial tracking record is invalid!');
  }

  // 5. Wait 25 seconds to verify NO automated advancement occurs
  console.log('\n5. Waiting 25 seconds to confirm NO automated scheduler advancements occur...');
  for (let s = 5; s <= 25; s += 5) {
    await sleep(5000);
    process.stdout.write(`   Waited ${s}s...\n`);
  }

  const checkAfterWait = await request({
    hostname: 'localhost',
    port: 8080,
    path: `/api/tracking/${trackingNumber}`,
    method: 'GET',
    headers: { Authorization: `Bearer ${custToken}` }
  });

  console.log(`\n   Status after wait: ${checkAfterWait.data.currentStatus}`);
  console.log(`   Checkpoint after wait: ${checkAfterWait.data.currentCheckpoint}`);
  console.log(`   History count after wait: ${checkAfterWait.data.history.length}`);

  if (checkAfterWait.data.currentStatus !== 'BOOKED' || checkAfterWait.data.history.length !== 1) {
    throw new Error('FAIL: Automated scheduler advanced the shipment unexpectedly!');
  }
  console.log('✓ PASS: Shipment stayed indefinitely at BOOKED with 1 checkpoint.\n');

  // 6. Manual Courier Update 1: Origin Hub Intake -> IN_TRANSIT
  console.log('6. Submitting Courier Manual Telemetry Update #1 (IN_TRANSIT)...');
  const update1 = await request({
    hostname: 'localhost',
    port: 8080,
    path: `/api/tracking/${trackingNumber}/update`,
    method: 'PATCH',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${courierToken}`
    }
  }, {
    status: 'IN_TRANSIT',
    checkpointName: 'Interstate Hub Sorting Depot',
    latitude: 13.0827,
    longitude: 80.2707
  });

  console.log(`   HTTP ${update1.status} | Updated Status: ${update1.data.currentStatus} | Checkpoint: ${update1.data.currentCheckpoint}`);
  console.log(`   Checkpoints recorded: ${update1.data.history.length}`);
  if (update1.status !== 200 || update1.data.history.length !== 2) {
    throw new Error('FAIL: Update 1 did not apply properly!');
  }
  console.log('✓ PASS: First courier update recorded.\n');

  // 7. Manual Courier Update 2: Destination Last-Mile -> OUT_FOR_DELIVERY
  console.log('7. Submitting Courier Manual Telemetry Update #2 (OUT_FOR_DELIVERY)...');
  const update2 = await request({
    hostname: 'localhost',
    port: 8080,
    path: `/api/tracking/${trackingNumber}/update`,
    method: 'PATCH',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${courierToken}`
    }
  }, {
    status: 'OUT_FOR_DELIVERY',
    checkpointName: 'Boston Metro Last-Mile Facility',
    latitude: 19.0760,
    longitude: 72.8777
  });

  console.log(`   HTTP ${update2.status} | Updated Status: ${update2.data.currentStatus} | Checkpoint: ${update2.data.currentCheckpoint}`);
  console.log(`   Checkpoints recorded: ${update2.data.history.length}`);
  if (update2.status !== 200 || update2.data.history.length !== 3) {
    throw new Error('FAIL: Update 2 did not apply properly!');
  }
  console.log('✓ PASS: Second courier update recorded.\n');

  // 8. Manual Courier Update 3: Final Delivery -> DELIVERED
  console.log('8. Submitting Courier Manual Telemetry Update #3 (DELIVERED)...');
  const update3 = await request({
    hostname: 'localhost',
    port: 8080,
    path: `/api/tracking/${trackingNumber}/update`,
    method: 'PATCH',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${courierToken}`
    }
  }, {
    status: 'DELIVERED',
    checkpointName: 'Recipient Signed at Front Desk',
    latitude: 28.6139,
    longitude: 77.2090
  });

  console.log(`   HTTP ${update3.status} | Final Status: ${update3.data.currentStatus}`);
  console.log(`   Total Checkpoints: ${update3.data.history.length}`);
  if (update3.status !== 200 || update3.data.currentStatus !== 'DELIVERED') {
    throw new Error('FAIL: Update 3 did not mark DELIVERED!');
  }
  console.log('✓ PASS: Final delivery completed.\n');

  // 9. Guard Check: Attempting to update an already-DELIVERED shipment must return 409 CONFLICT
  console.log('9. Testing 409 Conflict Guard against updating DELIVERED shipment...');
  const conflictRes = await request({
    hostname: 'localhost',
    port: 8080,
    path: `/api/tracking/${trackingNumber}/update`,
    method: 'PATCH',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${courierToken}`
    }
  }, {
    status: 'IN_TRANSIT',
    checkpointName: 'Post-Delivery Illegal Update',
    latitude: 10.0,
    longitude: 20.0
  });

  console.log(`   Attempt status code: HTTP ${conflictRes.status}`);
  if (conflictRes.status === 409) {
    console.log('✓ PASS: 409 Conflict returned as required when updating DELIVERED shipment.\n');
  } else {
    throw new Error(`FAIL: Expected 409 Conflict but got ${conflictRes.status}`);
  }

  // 10. Notifications check
  console.log('10. Auditing customer notifications...');
  const notifRes = await request({
    hostname: 'localhost',
    port: 8080,
    path: '/api/notifications/my-notifications',
    method: 'GET',
    headers: { Authorization: `Bearer ${custToken}` }
  });

  console.log(`   Retrieved ${notifRes.data.length} notifications:`);
  notifRes.data.forEach((n) => {
    console.log(`   - [${n.status}] (${n.channel}) : ${n.message}`);
  });

  console.log('\n================ ALL END-TO-END CHECKS PASSED SUCCESSFULLY ================');
}

run().catch((err) => {
  console.error('VERIFICATION FAILED:', err);
  process.exit(1);
});
