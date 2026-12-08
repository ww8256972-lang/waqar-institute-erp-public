import { test, expect } from '@playwright/test';

test('landing & verify pages load cleanly with zero mobile horizontal overflow', async ({ page }) => {
  // Navigate to landing page
  await page.goto('/');
  await expect(page).toHaveTitle(/Waqar Computer Institute/);
  await expect(page.getByRole('heading', { name: /Waqar Computer Institute ERP/ })).toBeVisible();
  await expect(page).toHaveURL('http://127.0.0.1:4173/');

  // No uncaught page errors on landing
  const pageErrors: string[] = [];
  page.on('pageerror', (err) => pageErrors.push(err.message));
  await page.waitForLoadState('networkidle');
  expect(pageErrors).toEqual([]);

  // Navigate to verify page
  await page.goto('/verify/');
  await expect(page).toHaveTitle(/Waqar Computer Institute • Official Credential Verification Portal/);
  await expect(page.getByRole('heading', { name: /Waqar Computer Institute ERP/ })).toBeVisible();
  await page.waitForLoadState('networkidle');
  expect(pageErrors).toEqual([]);

  // Zero horizontal overflow on mobile (iPhone SE / iPhone 14 Pro / Pixel 7 / Galaxy S9+)
  const scrollWidth = await page.evaluate(() => document.documentElement.scrollWidth);
  const innerWidth = await page.evaluate(() => window.innerWidth);
  expect(scrollWidth).toBeLessThanOrEqual(innerWidth + 2);
});

test('DOM XSS & path-traversal cert_id are rejected', async ({ page }) => {
  const dialogs: string[] = [];
  page.on('dialog', (dialog) => {
    dialogs.push(dialog.message());
    dialog.dismiss().catch(() => {});
  });

  const pageErrors: string[] = [];
  page.on('pageerror', (err) => pageErrors.push(err.message));

  // Attempt 1: reflected script via cert_id
  await page.goto('/verify/?cert_id=%3Cscript%3Ewindow.__xss=1%3C/script%3E');
  await page.waitForLoadState('networkidle');

  // No window.__xss leaked by the page
  const xssLeaked = await page.evaluate(() => (window as any).__xss);
  expect(xssLeaked).toBeUndefined();

  // No dialog/alert fired
  expect(dialogs).toEqual([]);

  // Page rejects invalid cert_id cleanly (badge invalid + NOT FOUND IN REGISTRY)
  await expect(page.getByText('UNVERIFIED')).toBeVisible();
  await expect(page.getByText('NOT FOUND IN REGISTRY')).toBeVisible();

  // Attempt 2: path traversal via cert_id
  await page.goto('/verify/?cert_id=..%2F..%2Fetc%2Fpasswd');
  await page.waitForLoadState('networkidle');

  // No window.__xss leaked
  const xssLeaked2 = await page.evaluate(() => (window as any).__xss);
  expect(xssLeaked2).toBeUndefined();

  // No dialog fired
  expect(dialogs).toEqual([]);

  // Invalid cert_id rejected cleanly
  await expect(page.getByText('UNVERIFIED')).toBeVisible();
  await expect(page.getByText('NOT FOUND IN REGISTRY')).toBeVisible();

  // No uncaught page errors from either attempt
  expect(pageErrors).toEqual([]);
});

test('valid-format cert_id renders honestly with no false verification claim', async ({ page }) => {
  const pageErrors: string[] = [];
  page.on('pageerror', (err) => pageErrors.push(err.message));

  // CI runners have live network access. Abort Firestore so the test
  // deterministically exercises the offline/failed-lookup fallback instead
  // of depending on whether this demo ID exists in the live registry.
  await page.route('https://firestore.googleapis.com/**', (route) => route.abort('failed'));

  await page.goto('/verify/?cert_id=WCI-2026-DEMO01');
  await page.waitForLoadState('networkidle');

  // Clean render: heading visible, cert id echoed back
  await expect(page.getByRole('heading', { name: /Waqar Computer Institute ERP/ })).toBeVisible();
  await expect(page.locator('#certIdInput')).toHaveValue('WCI-2026-DEMO01');

  // Firestore lookup will fail offline (no network / no live project) — page must render honestly,
  // not claim verification. It should show UNVERIFIED / NOT FOUND IN REGISTRY.
  await expect(page.getByText('UNVERIFIED')).toBeVisible();
  await expect(page.getByText('NOT FOUND IN REGISTRY')).toBeVisible();

  // Honest wording: no false "Ed25519 verified in browser" claim
  await expect(page.getByText(/verified against BOTH Cloud Firestore Registry and 64-byte Ed25519/)).not.toBeVisible();
  await expect(page.getByText(/QR ED25519 SIGNATURE \(DISPLAY ONLY\)/)).not.toBeVisible();
  expect(pageErrors).toEqual([]);
});

test('404 page renders cleanly on mobile with zero overflow', async ({ page }) => {
  const pageErrors: string[] = [];
  page.on('pageerror', (err) => pageErrors.push(err.message));

  await page.goto('/404.html');
  await page.waitForLoadState('networkidle');

  await expect(page).toHaveTitle(/Page Not Found • Waqar Computer Institute/);
  await expect(page.getByText(/Waqar Computer Institute Verification Portal/)).toBeVisible();
  await expect(page.getByRole('link', { name: /Open Certificate Verification/ })).toBeVisible();

  const scrollWidth = await page.evaluate(() => document.documentElement.scrollWidth);
  const innerWidth = await page.evaluate(() => window.innerWidth);
  expect(scrollWidth).toBeLessThanOrEqual(innerWidth + 2);
  expect(pageErrors).toEqual([]);
});