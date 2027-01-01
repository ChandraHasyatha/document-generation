import { expect, request, test, type APIRequestContext, type Page } from '@playwright/test';

const baseURL = process.env.PLAYWRIGHT_BASE_URL ?? 'http://127.0.0.1:3004';
const username = process.env.E2E_USERNAME ?? 'e2e-user';
const password = process.env.E2E_PASSWORD ?? 'e2e-password-change-me';

function uniqueSuffix(): string {
  return `${Date.now()}-${Math.random().toString(16).slice(2, 8)}`;
}

async function signIn(page: Page): Promise<string> {
  await page.goto('/');
  await page.getByLabel('Username').fill(username);
  await page.getByLabel('Password').fill(password);
  const loginResponse = page.waitForResponse((response) =>
    response.url().endsWith('/api/auth/login') && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Sign in to Document Studio' }).click();
  const response = await loginResponse;
  expect(response.ok(), 'UI login should succeed').toBeTruthy();
  const body = await response.json() as { accessToken: string };
  await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  return body.accessToken;
}

async function createTemplateInUi(page: Page, name: string): Promise<void> {
  await page.getByRole('link', { name: 'Templates' }).click();
  await page.getByRole('button', { name: 'New template' }).click();
  await page.getByLabel('Template name').fill(name);
  await page.getByLabel('HTML template').fill('<html><head><title>Test document</title></head><body><h1>{{number}}</h1><p>{{customer}}</p></body></html>');
  await page.getByLabel('CSS', { exact: true }).fill('body { font-family: sans-serif; }');
  await page.getByLabel('Sample data (JSON object)').fill('{"number":"SAMPLE-1","customer":"Sample customer"}');
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('button', { name: 'Create template' }).click();
  await expect(dialog).toBeHidden();
  await expect(page.getByText(name, { exact: true })).toBeVisible();
}

async function generateThroughUi(page: Page, templateName: string, number: string, customer: string): Promise<string> {
  await page.getByRole('link', { name: 'Generate document' }).click();
  await page.getByRole('textbox', { name: 'Template', exact: true }).click();
  await page.getByRole('option', { name: new RegExp(`^${templateName} · INVOICE$`) }).click();
  await page.getByLabel('Document data').fill(JSON.stringify({ number, customer }));
  await page.getByRole('button', { name: 'Queue PDF generation' }).click();
  const result = page.getByText(/Document #\d+ is now in the queue\./);
  await expect(result).toBeVisible();
  const text = await result.textContent();
  const match = text?.match(/Document #(\d+)/);
  expect(match, 'queued response includes a document ID').not.toBeNull();
  return match![1];
}

async function createTemplateAndDocumentsWithApi(token: string, name: string, count: number): Promise<APIRequestContext> {
  const api = await request.newContext({
    baseURL,
    extraHTTPHeaders: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
  });
  const templateResponse = await api.post('/api/templates', {
    data: {
      name,
      type: 'INVOICE',
      html: '<html><head><title>Pagination test</title></head><body><h1>{{number}}</h1></body></html>',
      css: '',
      sampleData: '{"number":"SAMPLE-PAGE"}',
    },
  });
  expect(templateResponse.status()).toBe(201);
  const template = await templateResponse.json() as { id: number };
  for (let index = 0; index < count; index += 1) {
    const response = await api.post('/api/documents', {
      data: { templateId: template.id, data: { number: `${name}-${index}` } },
    });
    expect(response.status()).toBe(202);
  }
  return api;
}

async function getCreatedDate(api: APIRequestContext, documentId: string): Promise<string> {
  const response = await api.get(`/api/documents/${documentId}`);
  expect(response.ok(), 'document details should expose the saved creation timestamp').toBeTruthy();
  const document = await response.json() as { createdAt: string };
  return document.createdAt.slice(0, 10);
}

function previousCalendarDate(date: string): string {
  const previous = new Date(`${date}T00:00:00Z`);
  previous.setUTCDate(previous.getUTCDate() - 1);
  return previous.toISOString().slice(0, 10);
}

test('signs in, creates a template, generates a PDF, and verifies READY in history', async ({ page }) => {
  const suffix = uniqueSuffix();
  const templateName = `E2E Invoice ${suffix}`;
  const invoiceNumber = `E2E-${suffix}`;
  await signIn(page);
  await createTemplateInUi(page, templateName);
  const documentId = await generateThroughUi(page, templateName, invoiceNumber, `Customer ${suffix}`);

  await page.getByRole('link', { name: 'View status' }).click();
  await expect(page.getByRole('heading', { name: `Document #${documentId}` })).toBeVisible();
  await expect(page.getByText('READY', { exact: true }).first()).toBeVisible({ timeout: 75_000 });
  await page.getByRole('link', { name: /Back to history/ }).click();
  await expect(page.getByRole('cell', { name: `#${documentId}`, exact: true })).toBeVisible();
  await expect(page.getByRole('cell', { name: templateName, exact: true })).toBeVisible();
});

test('filters history by template, READY status and inclusive date range, then clears filters', async ({ page }) => {
  const suffix = uniqueSuffix();
  const templateName = `E2E Filter ${suffix}`;
  const unrelatedTemplateName = `E2E Unrelated ${suffix}`;
  const token = await signIn(page);
  const api = await request.newContext({
    baseURL,
    extraHTTPHeaders: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
  });
  try {
  await createTemplateInUi(page, templateName);
  const documentId = await generateThroughUi(page, templateName, `FILTER-${suffix}`, `Customer ${suffix}`);
  await page.getByRole('link', { name: 'View status' }).click();
  await expect(page.getByText('READY', { exact: true }).first()).toBeVisible({ timeout: 75_000 });
  const createdDate = await getCreatedDate(api, documentId);

  await createTemplateInUi(page, unrelatedTemplateName);
  const unrelatedDocumentId = await generateThroughUi(
    page, unrelatedTemplateName, `UNRELATED-${suffix}`, `Unrelated customer ${suffix}`);
  await page.getByRole('link', { name: 'View status' }).click();
  await expect(page.getByText('READY', { exact: true }).first()).toBeVisible({ timeout: 75_000 });

  await page.getByRole('link', { name: 'Back to history' }).click();
  await page.getByRole('textbox', { name: 'Template', exact: true }).click();
  await page.getByRole('option', { name: templateName, exact: true }).click();
  await page.getByRole('textbox', { name: 'Status', exact: true }).click();
  await page.getByRole('option', { name: 'FAILED', exact: true }).click();
  await page.getByLabel('From Date').fill(createdDate);
  await page.getByLabel('To Date').fill(createdDate);
  await expect(page.getByText('No documents found')).toBeVisible();

  await page.getByRole('textbox', { name: 'Status', exact: true }).click();
  await page.getByRole('option', { name: 'READY', exact: true }).click();
  await expect(page.getByRole('cell', { name: `#${documentId}`, exact: true })).toBeVisible();
  await expect(page.getByRole('cell', { name: templateName, exact: true })).toBeVisible();
  await expect(page.getByRole('cell', { name: `#${unrelatedDocumentId}`, exact: true })).toHaveCount(0);
  await expect(page.locator('tbody tr')).toHaveCount(1);

  const outOfRangeDate = previousCalendarDate(createdDate);
  await page.getByLabel('From Date').fill(outOfRangeDate);
  await page.getByLabel('To Date').fill(outOfRangeDate);
  await expect(page.getByText('No documents found')).toBeVisible();
  await page.getByLabel('From Date').fill(createdDate);
  await page.getByLabel('To Date').fill(createdDate);
  await expect(page.getByRole('cell', { name: `#${documentId}`, exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Clear filters' }).click();
  await expect(page.getByLabel('From Date')).toHaveValue('');
  await expect(page.getByLabel('To Date')).toHaveValue('');
  await expect(page.getByRole('cell', { name: `#${documentId}`, exact: true })).toBeVisible();
  await expect(page.getByRole('cell', { name: `#${unrelatedDocumentId}`, exact: true })).toBeVisible();
  await expect(page.getByRole('cell', { name: unrelatedTemplateName, exact: true })).toBeVisible();
  } finally {
    await api.dispose();
  }
});

test('history pagination exposes the next page for more than ten filtered documents', async ({ page }) => {
  const suffix = uniqueSuffix();
  const templateName = `E2E Paging ${suffix}`;
  const token = await signIn(page);
  const api = await createTemplateAndDocumentsWithApi(token, templateName, 11);
  try {
    await page.getByRole('link', { name: 'Document history', exact: true }).click();
    await page.getByRole('textbox', { name: 'Template', exact: true }).click();
    await page.getByRole('option', { name: templateName, exact: true }).click();
    await expect(page.locator('tbody tr')).toHaveCount(10);
    await expect(page.getByText('11 documents', { exact: true })).toBeVisible();
    const firstPageIds = await page.locator('tbody tr td:first-child').allTextContents();
    await page.getByRole('button', { name: '2', exact: true }).click();
    await expect(page.locator('tbody tr')).toHaveCount(1);
    const remainingDocumentId = await page.locator('tbody tr td:first-child').textContent();
    expect(remainingDocumentId).not.toBeNull();
    expect(firstPageIds).not.toContain(remainingDocumentId);
  } finally {
    await api.dispose();
  }
});
