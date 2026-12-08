// Zero-dependency Node.js chaos suite (Sprint Phase 11 of 21).
// Run: node --test chaos/chaos_fault_injection.test.mjs
// Uses ONLY Node built-in modules - no npm install required.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { createServer } from 'node:net';
import http from 'node:http';
import net from 'node:net';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

function freePort() {
  return new Promise((resolve, reject) => {
    const srv = createServer();
    srv.once('error', reject);
    srv.listen(0, '127.0.0.1', () => {
      const { port } = srv.address();
      srv.close(() => resolve(port));
    });
  });
}

let child = null;
let PORT = 0;

function request(pathname, method = 'GET') {
  return new Promise((resolve, reject) => {
    const req = http.request(
      { host: '127.0.0.1', port: PORT, path: pathname, method, timeout: 5000 },
      (res) => {
        let body = '';
        res.on('data', (c) => (body += c));
        res.on('end', () => resolve({ status: res.statusCode, headers: res.headers, body }));
      }
    );
    req.on('error', reject);
    req.on('timeout', () => req.destroy(new Error(`request timeout: ${pathname}`)));
    req.end();
  });
}

async function waitReady(timeoutMs = 15000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    try {
      const r = await request('/index.html');
      if (r.status === 200) return;
    } catch {
      /* server not up yet */
    }
    await new Promise((r) => setTimeout(r, 200));
  }
  throw new Error('ci_hosting_server.py did not become ready');
}

before(async () => {
  // The free-port probe closes before the child rebinds: retry up to 3 times to
  // absorb the rare TOCTOU race on a busy shared runner.
  let lastErr = null;
  for (let attempt = 0; attempt < 3; attempt++) {
    PORT = await freePort();
    child = spawn(
      'python3',
      ['scripts/ci_hosting_server.py', '--port', String(PORT), '--dir', 'firebase/hosting-prod'],
      { cwd: ROOT, stdio: 'ignore' }
    );
    child.on('error', (err) => {
      lastErr = err;
    });
    try {
      await waitReady();
      return;
    } catch (err) {
      lastErr = err;
      if (child && !child.killed) child.kill('SIGKILL');
      child = null;
    }
  }
  throw lastErr || new Error('failed to start ci_hosting_server.py');
});

after(async () => {
  if (child && !child.killed) {
    const exited = new Promise((resolve) => child.once('exit', resolve));
    child.kill('SIGKILL');
    await Promise.race([exited, new Promise((resolve) => setTimeout(resolve, 2000))]);
  }
});

// ---------------------------------------------------------------------------
// Chaos 1 - path traversal, 404 and unsupported-method storm
// ---------------------------------------------------------------------------
test('chaos 1: traversal/404/method storm survives with real headers and recovers', async () => {
  const results = await Promise.all([
    request('/..%2f..%2ffirebase.json'),
    request('/../../etc/passwd'),
    request('/%2e%2e/firestore.rules'),
    request('/nonexistent-chaos-404'),
    request('/index.html', 'DELETE'),
    request('/verify/index.html', 'PUT'),
  ]);

  for (const r of results) {
    assert.ok([404, 405].includes(r.status), `unexpected status ${r.status}`);
    // Real headers from firebase.json hosting.headers must be present.
    assert.equal(r.headers['x-content-type-options'], 'nosniff');
    assert.equal(r.headers['x-frame-options'], 'DENY');
    assert.ok(String(r.headers['content-security-policy'] || '').includes("default-src 'self'"));
  }

  const bodies = results.map((r) => r.body).join('\n');
  assert.ok(!bodies.includes('"firestore"'), 'firebase.json must never leak');
  assert.ok(!/^root:/m.test(bodies), '/etc/passwd must never leak');
  assert.ok(!bodies.includes('rules_version'), 'firestore.rules must never leak');

  // Recovery: the server still serves clean clients immediately after the burst.
  assert.equal((await request('/index.html')).status, 200);
  assert.equal((await request('/verify/')).status, 200);
});

// ---------------------------------------------------------------------------
// Chaos 2 - abrupt TCP reset / truncated HTTP request survival
// ---------------------------------------------------------------------------
test('chaos 2: truncated and garbage TCP clients cannot kill the server', async () => {
  const openAndAbuse = (payload) =>
    new Promise((resolve) => {
      const sock = net.connect(PORT, '127.0.0.1', () => {
        sock.write(payload);
        setTimeout(() => {
          sock.destroy();
          resolve();
        }, 50);
      });
      sock.on('error', () => resolve());
    });

  await openAndAbuse('GET /index.html HTTP/1.1\r\nHost: x\r\n'); // truncated headers
  await openAndAbuse('\x00\x01garbage not http at all\r\n\r\n'); // garbage bytes
  await openAndAbuse('POST / HTTP/1.1\r\nHost: x\r\nContent-Length: 999\r\n\r\nshort'); // lying length

  const r = await request('/index.html');
  assert.equal(r.status, 200);
  assert.equal(r.headers['x-frame-options'], 'DENY');
});

// ---------------------------------------------------------------------------
// Chaos 3 - firestore.rules fail-closed boundary audit
// ---------------------------------------------------------------------------
test('chaos 3: firestore.rules keeps fail-closed boundaries', () => {
  const rules = fs.readFileSync(path.join(ROOT, 'firestore.rules'), 'utf8');

  assert.match(rules, /match \/\{document=\*\*\} \{[\s\S]*?allow read, write: if false;/);
  assert.ok(!/allow read, write: if true/.test(rules), 'no wildcard allow may exist');

  const blockOf = (name) => {
    const i = rules.indexOf(`match /${name}/`);
    assert.ok(i >= 0, `missing rules block for ${name}`);
    const j = rules.indexOf('\n    match /', i + 10);
    return rules.slice(i, j === -1 ? rules.length : j);
  };

  const utr = blockOf('used_utr_locks');
  assert.match(utr, /allow update: if false;/, 'UTR claim must be immutable');
  assert.match(utr, /allow delete: if isAdmin\(\);/, 'UTR release must be admin-only');
  assert.match(utr, /!exists\(\/databases\/\$\(database\)\/documents\/used_utr_locks\/\$\(utrNumber\)\)/);

  const vault = blockOf('studentFaceVault');
  const writeLines = vault.split('\n').filter((l) => /allow (create|update|delete)/.test(l));
  assert.ok(writeLines.length >= 2, 'vault write rules expected');
  for (const line of writeLines) {
    // isAdmin() must be the FIRST condition and must not be OR-ed with anything
    // (a substring check alone would accept `isAdmin() || isSignedIn()`).
    assert.match(line, /:\s*if isAdmin\(\)/, `vault write must start with the admin gate: ${line.trim()}`);
    assert.ok(!line.includes('||'), `vault write must not OR in another role: ${line.trim()}`);
  }
  assert.doesNotMatch(vault, /allow create, update: if isSignedIn/);
});

// ---------------------------------------------------------------------------
// Chaos 4 - functions/index.js privileged endpoint guard audit
// ---------------------------------------------------------------------------
test('chaos 4: privileged cloud functions stay auth-guarded', () => {
  const src = fs.readFileSync(path.join(ROOT, 'functions/index.js'), 'utf8');

  // Exact handler body: from this export up to the NEXT export, so a later
  // function can never satisfy an assertion for this one.
  const functionBody = (exportName) => {
    const marker = `exports.${exportName}`;
    const i = src.indexOf(marker);
    assert.ok(i > 0, `missing ${exportName}`);
    const next = src.indexOf('\nexports.', i + marker.length);
    return src.slice(i, next === -1 ? src.length : next);
  };

  const guardedHttp = (exportName) => {
    const body = functionBody(exportName);
    assert.match(
      body,
      /req\.(headers\.authorization|header\("Authorization"\))/,
      `${exportName} must read the Authorization header`
    );
    assert.match(body, /401/, `${exportName} must reject unauthenticated calls with 401`);
    assert.match(body, /verifyIdToken/, `${exportName} must verify the Firebase ID token`);
  };
  guardedHttp('gradeExamSubmission');
  guardedHttp('startExamSession');

  // Callable endpoint: identity comes from request.auth, never the client payload.
  const qr = functionBody('markQrAttendance');
  assert.match(qr, /request\.auth\?\.uid/);
  assert.match(qr, /unauthenticated/);
  assert.match(qr, /permission-denied/);
  assert.match(qr, /checkAndConsumeServerRateLimit/);

  // Admin gate fails closed on a non-admin claim before any other check, and
  // never short-circuits to `return true`.
  const adminGate = src.slice(
    src.indexOf('function isAdminAuthorized'),
    src.indexOf('\n}', src.indexOf('function isAdminAuthorized'))
  );
  assert.match(adminGate, /if \(resolveAuthoritativeRole\(decodedToken\) !== "admin"\) return false;/);
  assert.match(adminGate, /userData\?\.isAdmin === true/);
  assert.doesNotMatch(adminGate, /return true;/);
});
