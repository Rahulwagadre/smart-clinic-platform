// Load test for booking. It registers its own clinic, so it does not touch other data.
//
//   node load-test/booking.mjs [people at once] [seconds]      for example: node load-test/booking.mjs 50 30
//
// Needs Node 22 or newer and the running app. Another address: API=https://example.com node load-test/booking.mjs
// Run it only against your own copy, never against someone else's server.

const API = `${process.env.API ?? "http://localhost:8080"}/api/v1`;
const PEOPLE = Number(process.argv[2] ?? 50);
const SECONDS = Number(process.argv[3] ?? 30);
const DOCTORS = 10;
const PATIENTS = 50;
const PASSWORD = "Password123";
const DAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"];
const run = Date.now();

async function send(method, path, token, body) {
  const start = performance.now();
  const response = await fetch(API + path, {
    method,
    headers: { "Content-Type": "application/json", ...(token && { Authorization: `Bearer ${token}` }) },
    body: body && JSON.stringify(body),
  });
  const text = await response.text();
  return { status: response.status, ms: performance.now() - start, data: text ? JSON.parse(text) : null };
}

async function must(...request) {
  const result = await send(...request);
  if (result.status >= 300) throw new Error(`${request[0]} ${request[1]} gave ${result.status}: ${JSON.stringify(result.data)}`);
  return result.data;
}

const login = async (email, password) => (await must("POST", "/auth/login", null, { email, password })).token;

async function waitUntil(what, condition, seconds = 120) {
  const start = performance.now();
  while (!(await condition())) {
    if (performance.now() - start > seconds * 1000) throw new Error(`Gave up waiting: ${what}`);
    await new Promise((resolve) => setTimeout(resolve, 200));
  }
  return (performance.now() - start) / 1000;
}

/** Many people work at the same time. Each starts the next request as soon as the last one is answered. */
async function load(seconds, request) {
  const results = [];
  const start = performance.now();
  await Promise.all(Array.from({ length: PEOPLE }, async () => {
    while (performance.now() - start < seconds * 1000) {
      const result = await request();
      if (!result) return;
      results.push(result);
    }
  }));
  return { results, seconds: (performance.now() - start) / 1000 };
}

function report(name, { results, seconds }, expected) {
  const times = results.map((result) => result.ms).sort((a, b) => a - b);
  const percentile = (p) => Math.round(times[Math.min(times.length - 1, Math.floor(times.length * p))]);
  const failed = results.filter((result) => result.status !== expected).length;
  console.log(`${name.padEnd(22)} ${String(Math.round(results.length / seconds)).padStart(5)} per second` +
    `   half within ${percentile(0.5)} ms, 95% within ${percentile(0.95)} ms, 99% within ${percentile(0.99)} ms` +
    `   ${results.length} requests, ${failed} failed`);
  return failed;
}

const problems = [];
const check = (text, ok) => {
  console.log(`${ok ? "OK  " : "FAIL"} ${text}`);
  if (!ok) problems.push(text);
};

// A clinic with ten doctors who work around the clock, so that there are enough free times.
console.log(`Preparing a clinic with ${DOCTORS} doctors ...`);
const email = `load-${run}@example.com`;
await must("POST", "/clinics", null, { clinicName: "Load Test Clinic", email, password: PASSWORD, phone: "9000000000" });
const admin = await login(email, PASSWORD);
await must("PUT", "/clinic-settings", admin, { slotDurationMinutes: 5, bufferTimeMinutes: 0 });
const doctorTokens = [];
for (let i = 0; i < DOCTORS; i++) {
  const doctorEmail = `load-doctor-${run}-${i}@example.com`;
  const { temporaryPassword } = await must("POST", "/staff", admin, { name: `Dr ${i}`, email: doctorEmail, role: "DOCTOR" });
  const token = await login(doctorEmail, temporaryPassword);
  doctorTokens.push((await must("POST", "/auth/change-password", token,
    { currentPassword: temporaryPassword, newPassword: PASSWORD })).token);
}
await waitUntil("doctors in scheduling", async () => (await must("GET", "/doctors", admin)).length === DOCTORS);
const doctors = await must("GET", "/doctors", admin);
await Promise.all(doctors.flatMap((doctor) => DAYS.map((day) =>
  must("PUT", `/doctors/${doctor.id}/availability/${day}`, admin, { startTime: "00:00", endTime: "23:55" }))));
const patients = [];
for (let i = 0; i < PATIENTS; i++) {
  patients.push((await must("POST", "/patients", admin, { name: `Patient ${i}`, phone: "9000000000" })).id);
}

const { today } = await must("GET", "/clinic-settings", admin);
const dates = Array.from({ length: 13 }, (_, i) => {
  const date = new Date(`${today}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + i + 1);
  return date.toISOString().slice(0, 10);
});
const slots = [];
for (const date of dates) {
  const lists = await Promise.all(doctors.map((doctor) => must("GET", `/doctors/${doctor.id}/slots?date=${date}`, admin)));
  slots.push(...lists.flat().map((slot) => slot.id));
}
// Mixed, so that neighbouring requests do not all concern the same doctor.
for (let i = slots.length - 1; i > 0; i--) {
  const j = Math.floor(Math.random() * (i + 1));
  [slots[i], slots[j]] = [slots[j], slots[i]];
}

let next = 0;
const pick = (list) => list[Math.floor(Math.random() * list.length)];
const book = (slotId) => send("POST", "/appointments", admin, { slotId, patientId: pick(patients), reason: "Load test" });
const wantedSlot = slots.pop();

console.log(`Warming up, then ${PEOPLE} people at once for ${SECONDS} seconds each ...\n`);
const warmUp = await load(5, () => book(slots[next++]));
const booking = await load(SECONDS, () => (next < slots.length ? book(slots[next++]) : null));
const viewing = await load(SECONDS, () => send("GET", `/doctors/${pick(doctors).id}/slots?date=${pick(dates)}`, admin));
const searching = await load(SECONDS, () => send("GET", `/patients?query=Patient%20${Math.floor(Math.random() * 10)}`, admin));

const failures = report("Bookings", booking, 201) + report("Free times of a day", viewing, 200) + report("Patient searches", searching, 200);
console.log();
check("No request failed", failures === 0);

const race = await Promise.all(Array.from({ length: 200 }, () => book(wantedSlot)));
const won = race.filter((result) => result.status === 201).length;
const refused = race.filter((result) => result.status === 409).length;
check(`200 people wanted the same time: ${won} got it, ${refused} were told that it is taken`, won === 1 && refused === 199);

const accepted = [...warmUp.results, ...booking.results].filter((result) => result.status === 201).length + won;
let saved = 0;
for (const date of dates) saved += (await must("GET", `/appointments/summary?date=${date}`, admin)).BOOKED;
check(`${accepted} bookings were confirmed and ${saved} are saved`, accepted === saved);

let alerts = 0;
await waitUntil("all alerts", async () => {
  const counts = await Promise.all(doctorTokens.map(async (token) => (await must("GET", "/notifications", token)).unread));
  alerts = counts.reduce((sum, count) => sum + count, 0);
  return alerts >= accepted;
}).catch(() => {});
check(`${alerts} alerts reached the doctors through Kafka`, alerts === accepted);

process.exit(problems.length ? 1 : 0);
