/**
 * Seed Demo Data Script for TraceIt Logistics
 * 
 * - Idempotent / Safe to re-run
 * - Uses real API calls via Gateway (http://localhost:8080)
 * - Provisions realistic accounts, shipments, tracking telemetry, and notifications
 */

const BASE_URL = process.env.BASE_URL || process.env.GATEWAY_URL || 'http://localhost:8080';

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function apiCall(endpoint, method = 'GET', body = null, token = null) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  const options = { method, headers };
  if (body) {
    options.body = JSON.stringify(body);
  }

  const res = await fetch(`${BASE_URL}${endpoint}`, options);
  let data;
  const contentType = res.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    data = await res.json();
  } else {
    data = await res.text();
  }

  return { status: res.status, ok: res.ok, data };
}

async function loginOrRegister(username, email, password, role) {
  // First attempt to login
  let loginRes = await apiCall('/api/auth/login', 'POST', { username, password });
  if (loginRes.ok && loginRes.data && loginRes.data.token) {
    return loginRes.data.token;
  }

  // If login failed, try registering
  const regRes = await apiCall('/api/auth/register', 'POST', {
    username,
    email,
    password,
    role: role.replace('ROLE_', '') // Send CUSTOMER or COURIER
  });

  if (!regRes.ok && regRes.status !== 400) {
    throw new Error(`Failed to register ${username}: ${JSON.stringify(regRes.data)}`);
  }

  // Login after registering
  loginRes = await apiCall('/api/auth/login', 'POST', { username, password });
  if (!loginRes.ok || !loginRes.data || !loginRes.data.token) {
    throw new Error(`Failed to login ${username} after registration: ${JSON.stringify(loginRes.data)}`);
  }

  return loginRes.data.token;
}

async function verifyAdmin() {
  const adminLogin = await apiCall('/api/auth/login', 'POST', {
    username: 'admin',
    password: 'AdminPass123!'
  });
  if (!adminLogin.ok || !adminLogin.data || !adminLogin.data.token) {
    throw new Error('Default admin account verification failed!');
  }
  return adminLogin.data.token;
}

async function getExistingShipments(token) {
  const res = await apiCall('/api/shipments/my-shipments', 'GET', null, token);
  if (res.ok && Array.isArray(res.data)) {
    return res.data;
  }
  return [];
}

async function main() {
  console.log('========================================================================');
  console.log('       TRACEIT LOGISTICS — SEEDING REPEATABLE DEMO DATA');
  console.log('========================================================================\n');

  // 1. Verify Admin & Provision Demo Users
  console.log('1. Setting up demo accounts...');
  const adminToken = await verifyAdmin();
  console.log('  ✓ System Admin verified [admin / AdminPass123!]');

  const priyaToken = await loginOrRegister('priya_customer', 'priya.sharma@example.com', 'PriyaDemo@2026', 'ROLE_CUSTOMER');
  console.log('  ✓ Customer 1 verified/created [priya_customer / PriyaDemo@2026]');

  const arjunToken = await loginOrRegister('arjun_customer', 'arjun.mehta@example.com', 'ArjunDemo@2026', 'ROLE_CUSTOMER');
  console.log('  ✓ Customer 2 verified/created [arjun_customer / ArjunDemo@2026]');

  const raviToken = await loginOrRegister('ravi_courier', 'ravi.courier@traceit.com', 'RaviDemo@2026', 'ROLE_COURIER');
  console.log('  ✓ Courier verified/created   [ravi_courier / RaviDemo@2026]\n');

  // Check existing shipments to ensure idempotency
  const priyaExisting = await getExistingShipments(priyaToken);
  const arjunExisting = await getExistingShipments(arjunToken);

  const demoShipments = [];

  // ============================================================================
  // SHIPMENT 1: Priya - Freshly Booked (Shows Initial State)
  // ============================================================================
  console.log('2. Provisioning Shipment #1 (Initial BOOKED State - Priya)...');
  let s1 = priyaExisting.find(s => s.packageDetails && s.packageDetails.includes('High-Precision Laboratory Spectrometer'));
  if (!s1) {
    const bookRes = await apiCall('/api/shipments', 'POST', {
      pickupAddress: 'Bengaluru Electronic City Phase 1, Karnataka',
      deliveryAddress: 'Whitefield IT Export Zone, Bengaluru, Karnataka',
      packageDetails: 'High-Precision Laboratory Spectrometer (Fragile, 3.2kg)'
    }, priyaToken);
    s1 = bookRes.data;
    console.log(`  ✓ Booked new: ${s1.trackingNumber}`);
  } else {
    console.log(`  ✓ Already exists: ${s1.trackingNumber}`);
  }
  demoShipments.push({
    scenario: 'Scenario 1: Initial Booking (Fresh BOOKED State)',
    trackingNumber: s1.trackingNumber,
    customer: 'priya_customer',
    currentStatus: s1.status,
    route: 'Electronic City -> Whitefield (Bengaluru)',
    description: s1.packageDetails,
    guideNotes: 'Search this to demo a brand new shipment with 1 initial checkpoint.'
  });

  // ============================================================================
  // SHIPMENT 2: Priya - In Transit (Multi-Checkpoint Route)
  // ============================================================================
  console.log('3. Provisioning Shipment #2 (Multi-Checkpoint IN_TRANSIT - Priya)...');
  let s2 = priyaExisting.find(s => s.packageDetails && s.packageDetails.includes('Industrial IoT Telemetry Sensor Gateway'));
  if (!s2) {
    const bookRes = await apiCall('/api/shipments', 'POST', {
      pickupAddress: 'Chhatrapati Shivaji Terminal Cargo Hub, Mumbai, Maharashtra',
      deliveryAddress: 'Hinjewadi Phase 2 Tech Park, Pune, Maharashtra',
      packageDetails: 'Industrial IoT Telemetry Sensor Gateway Array (12.5kg)'
    }, priyaToken);
    s2 = bookRes.data;
    console.log(`  ✓ Booked new: ${s2.trackingNumber}`);
    
    // Advance via Courier to IN_TRANSIT with multiple checkpoints
    await sleep(600);
    await apiCall(`/api/tracking/${s2.trackingNumber}/update`, 'PATCH', {
      status: 'IN_TRANSIT',
      checkpointName: 'Navi Mumbai Expressway Central Dispatch',
      latitude: 19.0330,
      longitude: 73.0297
    }, raviToken);

    await sleep(600);
    await apiCall(`/api/tracking/${s2.trackingNumber}/update`, 'PATCH', {
      status: 'IN_TRANSIT',
      checkpointName: 'Lonavala Western Ghats Freight Transit Hub',
      latitude: 18.7557,
      longitude: 73.4091
    }, raviToken);
    console.log(`  ✓ Advanced to IN_TRANSIT with 3 checkpoints.`);
  } else {
    console.log(`  ✓ Already exists: ${s2.trackingNumber}`);
  }
  demoShipments.push({
    scenario: 'Scenario 2: Active Transit (IN_TRANSIT Route & Checkpoints)',
    trackingNumber: s2.trackingNumber,
    customer: 'priya_customer',
    currentStatus: 'IN_TRANSIT',
    route: 'Mumbai Cargo Hub -> Pune Tech Park',
    description: s2.packageDetails,
    guideNotes: 'Search this to demo live route history progression across Western Ghats.'
  });

  // ============================================================================
  // SHIPMENT 3: Arjun - Out For Delivery (Destination Last Mile)
  // ============================================================================
  console.log('4. Provisioning Shipment #3 (OUT_FOR_DELIVERY Last Mile - Arjun)...');
  let s3 = arjunExisting.find(s => s.packageDetails && s.packageDetails.includes('Custom Architectural Sapphire Blueprints'));
  if (!s3) {
    const bookRes = await apiCall('/api/shipments', 'POST', {
      pickupAddress: 'Connaught Place Financial Center, New Delhi',
      deliveryAddress: 'Cyber City Tower B, DLF Phase 2, Gurugram, Haryana',
      packageDetails: 'Custom Architectural Sapphire Blueprints (Express Courier)'
    }, arjunToken);
    s3 = bookRes.data;
    console.log(`  ✓ Booked new: ${s3.trackingNumber}`);

    // Advance via Courier
    await sleep(600);
    await apiCall(`/api/tracking/${s3.trackingNumber}/update`, 'PATCH', {
      status: 'IN_TRANSIT',
      checkpointName: 'Indira Gandhi International Cargo Sorting Center',
      latitude: 28.5562,
      longitude: 77.1000
    }, raviToken);

    await sleep(600);
    await apiCall(`/api/tracking/${s3.trackingNumber}/update`, 'PATCH', {
      status: 'OUT_FOR_DELIVERY',
      checkpointName: 'Gurugram Metro Last-Mile Distribution Van #4',
      latitude: 28.4900,
      longitude: 77.0880
    }, raviToken);
    console.log(`  ✓ Advanced to OUT_FOR_DELIVERY.`);
  } else {
    console.log(`  ✓ Already exists: ${s3.trackingNumber}`);
  }
  demoShipments.push({
    scenario: 'Scenario 3: Out For Delivery (Last-Mile Telemetry)',
    trackingNumber: s3.trackingNumber,
    customer: 'arjun_customer',
    currentStatus: 'OUT_FOR_DELIVERY',
    route: 'Connaught Place, Delhi -> Cyber City, Gurugram',
    description: s3.packageDetails,
    guideNotes: 'Search this to show OUT_FOR_DELIVERY status with van dispatch alerts.'
  });

  // ============================================================================
  // SHIPMENT 4: Arjun - Delivered (409 Conflict Guard Demo)
  // ============================================================================
  console.log('5. Provisioning Shipment #4 (DELIVERED & 409 Conflict Guard - Arjun)...');
  let s4 = arjunExisting.find(s => s.packageDetails && s.packageDetails.includes('Certified Cold-Chain Medical Vaccines'));
  if (!s4) {
    const bookRes = await apiCall('/api/shipments', 'POST', {
      pickupAddress: 'Serum Institute Biopharma Terminal, Pune, Maharashtra',
      deliveryAddress: 'Apollo Multi-Specialty Hospital, Chennai, Tamil Nadu',
      packageDetails: 'Certified Cold-Chain Medical Vaccines (-20°C Monitored)'
    }, arjunToken);
    s4 = bookRes.data;
    console.log(`  ✓ Booked new: ${s4.trackingNumber}`);

    await sleep(600);
    await apiCall(`/api/tracking/${s4.trackingNumber}/update`, 'PATCH', {
      status: 'IN_TRANSIT',
      checkpointName: 'Hyderabad South National Logistics Corridor',
      latitude: 17.3850,
      longitude: 78.4867
    }, raviToken);

    await sleep(600);
    await apiCall(`/api/tracking/${s4.trackingNumber}/update`, 'PATCH', {
      status: 'OUT_FOR_DELIVERY',
      checkpointName: 'Greams Road Medical District Hub, Chennai',
      latitude: 13.0583,
      longitude: 80.2520
    }, raviToken);

    await sleep(600);
    await apiCall(`/api/tracking/${s4.trackingNumber}/update`, 'PATCH', {
      status: 'DELIVERED',
      checkpointName: 'Delivered to Chief Medical Officer (Signed: Dr. S. Rao)',
      latitude: 13.0601,
      longitude: 80.2514
    }, raviToken);
    console.log(`  ✓ Advanced to DELIVERED.`);
  } else {
    console.log(`  ✓ Already exists: ${s4.trackingNumber}`);
  }
  demoShipments.push({
    scenario: 'Scenario 4: Fully Delivered (Demonstrates 409 Conflict Guard)',
    trackingNumber: s4.trackingNumber,
    customer: 'arjun_customer',
    currentStatus: 'DELIVERED',
    route: 'Pune Biopharma -> Apollo Hospital, Chennai',
    description: s4.packageDetails,
    guideNotes: 'Use in Courier Console to demonstrate that updates to DELIVERED return 409 Conflict.'
  });

  // ============================================================================
  // SHIPMENT 5: Priya - Clean BOOKED for Live Courier Console Demonstration
  // ============================================================================
  console.log('6. Provisioning Shipment #5 (Live Courier Review Demonstration - Priya)...');
  let s5 = priyaExisting.find(s => s.packageDetails && s.packageDetails.includes('Solar Photovoltaic Inverter Controller'));
  if (!s5) {
    const bookRes = await apiCall('/api/shipments', 'POST', {
      pickupAddress: 'Peenya Industrial Estate, Bengaluru, Karnataka',
      deliveryAddress: 'Mysuru Clean Energy Solar Farm Sector 4, Karnataka',
      packageDetails: 'Solar Photovoltaic Inverter Controller (Heavy Cargo, 18.0kg)'
    }, priyaToken);
    s5 = bookRes.data;
    console.log(`  ✓ Booked new: ${s5.trackingNumber}`);
  } else {
    console.log(`  ✓ Already exists: ${s5.trackingNumber}`);
  }
  demoShipments.push({
    scenario: 'Scenario 5: Live Review Walkthrough (Ready for live Courier update)',
    trackingNumber: s5.trackingNumber,
    customer: 'priya_customer',
    currentStatus: s5.status,
    route: 'Peenya, Bengaluru -> Solar Farm, Mysuru',
    description: s5.packageDetails,
    guideNotes: 'KEEP THIS UNMODIFIED. Paste this into Courier Console during the review demo to perform a live update!'
  });

  // ============================================================================
  // NOTIFICATIONS AUDIT CONFIRMATION
  // ============================================================================
  console.log('\n7. Verifying generated notifications...');
  const priyaNotifs = await apiCall('/api/notifications/my-notifications', 'GET', null, priyaToken);
  const arjunNotifs = await apiCall('/api/notifications/my-notifications', 'GET', null, arjunToken);
  console.log(`  ✓ priya_customer has ${Array.isArray(priyaNotifs.data) ? priyaNotifs.data.length : 0} notifications recorded in PostgreSQL.`);
  console.log(`  ✓ arjun_customer has ${Array.isArray(arjunNotifs.data) ? arjunNotifs.data.length : 0} notifications recorded in PostgreSQL.`);

  // ============================================================================
  // PRINT CHEAT SHEET
  // ============================================================================
  console.log('\n====================================================================================================');
  console.log('                     📋 TRACEIT LOGISTICS — LIVE REVIEW DEMO CHEAT SHEET');
  console.log('====================================================================================================');
  console.log('\n🔐 DEMO USER ACCOUNTS:');
  console.log('----------------------------------------------------------------------------------------------------');
  console.log('Role       | Username        | Password         | Purpose');
  console.log('-----------+-----------------+------------------+---------------------------------------------------');
  console.log('CUSTOMER   | priya_customer  | PriyaDemo@2026   | Books shipments, views customer notifications');
  console.log('CUSTOMER   | arjun_customer  | ArjunDemo@2026   | Books shipments, views customer notifications');
  console.log('COURIER    | ravi_courier    | RaviDemo@2026    | Performs live GPS telemetry updates on map console');
  console.log('ADMIN      | admin           | AdminPass123!    | Seeded system administrator');
  console.log('----------------------------------------------------------------------------------------------------');

  console.log('\n📦 DEMO SHIPMENTS & TRACKING NUMBER DIRECTORY:');
  console.log('----------------------------------------------------------------------------------------------------');
  demoShipments.forEach((item, index) => {
    console.log(`\n[${index + 1}] ${item.scenario.toUpperCase()}`);
    console.log(`    ➤ Waybill / Tracking No : \x1b[36m\x1b[1m${item.trackingNumber}\x1b[0m`);
    console.log(`    ➤ Current Status        : \x1b[32m${item.currentStatus}\x1b[0m`);
    console.log(`    ➤ Booked By             : ${item.customer}`);
    console.log(`    ➤ Route Corridor        : ${item.route}`);
    console.log(`    ➤ Cargo Description     : ${item.description}`);
    console.log(`    ➤ Demo Talking Point    : ${item.guideNotes}`);
  });
  console.log('\n====================================================================================================\n');
}

main().catch((err) => {
  console.error('\n❌ ERROR RUNNING SEED SCRIPT:', err);
  process.exit(1);
});
