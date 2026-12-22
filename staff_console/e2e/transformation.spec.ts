import { randomUUID } from 'node:crypto';
import { test, expect, type Page } from '@playwright/test';

const api = 'http://127.0.0.1:18081';

test.beforeEach(async ({ request, page }) => {
  const id = randomUUID();
  const customer = {
    id,
    name: 'Alex ' + id.slice(0, 8),
    email: id + '@example.org',
    dateOfBirth: '1990-05-01',
  };
  const created = await request.post(api + '/customer-cache', { data: customer });
  await expect(created).toBeOK();
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Transformationspläne' })).toBeVisible();
  await page.getByRole('combobox', { name: 'Sprache' }).selectOption('en');
  await page.getByRole('combobox', { name: /Customer/ }).selectOption(id);
  await expect(page.getByLabel('Training goals')).toBeEnabled();
});

async function section(page: Page, name: string) {
  await page.getByRole('navigation').getByRole('button', { name, exact: true }).tap();
}

async function assessment(page: Page) {
  await page.getByLabel('Training goals').fill('Build strength');
  await page.getByLabel('Training experience').fill('Beginner');
  await page.getByLabel(/Conditions, injuries/).fill('None');
  await page.getByLabel('Meals and nutrition habits').fill('Regular meals');
  await page.getByLabel(/Sleep, stress/).fill('Seven hours');
  await page.getByLabel(/Maintenance kcal/).fill('2400');
  await section(page, 'seca');
  await page.getByLabel('Weight · kg').fill('80');
  await section(page, 'Machines');
  await page.getByRole('checkbox', { name: 'fle-xx Hip' }).check();
}

async function generate(page: Page) {
  await section(page, 'Review');
  await page.getByLabel(/I checked suitability/).check();
  await page.getByRole('button', { name: /Create local draft/ }).tap();
}

test('the chosen seca visit supplies the measurements and leaves missing results blank', async ({
  page,
}) => {
  await section(page, 'seca');
  const csv =
    '"Wert","Einheit","9 May 2025 at 09:00","1 Mar 2025 at 10:00"\n' +
    '"Gewicht","kg","78.5","80"\n"Skelettmuskelmasse","kg","","31.3"';
  await page
    .getByLabel(/seca TableView/)
    .setInputFiles({ name: 'visits.csv', mimeType: 'text/csv', buffer: Buffer.from(csv) });
  const visit = page.getByRole('combobox', { name: /visits/ });
  await visit.selectOption({ label: '1 Mar 2025 at 10:00 · 80 kg' });
  await expect(page.getByLabel('Skeletal muscle · kg')).toHaveValue('31.3');
  await visit.selectOption({ label: '9 May 2025 at 09:00 · 78.5 kg' });
  await expect(page.getByLabel('Weight · kg')).toHaveValue('78.5');
  await expect(page.getByLabel('Skeletal muscle · kg')).toHaveValue('');
});

test('an incomplete Hub result reopens the relevant assessment panel', async ({ page }) => {
  await assessment(page);
  await section(page, 'Flexibility');
  await page.getByRole('button', { name: /Add flexibility test/ }).tap();
  await page.getByLabel('Test and side').fill('Left shoulder');
  await generate(page);
  await expect(page.getByLabel('Hub result')).toBeFocused();
});

test('approval creates a downloadable PDF and a reusable check-in', async ({ page }) => {
  await assessment(page);
  await section(page, 'Flexibility');
  await page.getByRole('button', { name: /Add flexibility test/ }).tap();
  await page.getByLabel('Test and side').fill('Left shoulder');
  await page.getByLabel('Hub result').fill('75°');
  await generate(page);
  const approve = page.getByRole('button', { name: /Approve & save/ });
  await expect(approve).toBeDisabled();
  await page.getByLabel(/I checked the equipment/).check();
  await approve.tap();
  const download = page.waitForEvent('download');
  await page.getByRole('link', { name: /Download customer PDF/ }).tap();
  expect(await (await download).failure()).toBeNull();

  const customer = await page.getByRole('combobox', { name: /Customer/ }).inputValue();
  await page.reload();
  await page.getByRole('combobox', { name: /Customer/ }).selectOption(customer);
  await page.getByText(/latest saved/).tap();
  await expect(page.getByText(/Left shoulder · 75°/)).toBeVisible();
  await page.getByRole('button', { name: 'New check-in' }).tap();
  await section(page, 'Flexibility');
  await expect(page.getByLabel('Test and side')).toHaveValue('Left shoulder');
  await expect(page.getByLabel('Hub result')).toHaveValue('');
});

// Replace only the nondeterministic suggestions. The plan still comes from Spring.
test('a proposed removal needs an explanation and a trainer decision', async ({ page }) => {
  await assessment(page);
  await page.route('**/draft', async (route) => {
    const response = await route.fetch();
    const draft = await response.json();
    draft.suggestions = [
      { action: 'REMOVE', machine: 'hip', reason: 'Recheck hip mobility first.' },
    ];
    await route.fulfill({ response, json: draft });
  });
  await generate(page);
  await expect(page.getByText('Recheck hip mobility first.')).toBeVisible();
  const machine = page.getByRole('combobox', { name: 'Machine', exact: true });
  await expect(machine).toHaveValue('hip');
  await page.getByRole('button', { name: 'Keep machine' }).tap();
  await expect(machine).toHaveValue('hip');
  await expect(page.getByLabel(/I checked the equipment/)).toBeVisible();
});

test('a trainer can inspect sharing and choose a local draft with cloud access disabled', async ({
  page,
}) => {
  await assessment(page);
  await section(page, 'Review');
  await page.getByLabel(/I checked suitability/).check();
  await page.getByRole('checkbox', { name: 'Mobility' }).check();
  await page.getByRole('button', { name: /Preview AI sharing/ }).tap();
  await expect(page.getByText(/Cloud planning is disabled/)).toBeVisible();
  await page.getByText(/Exact coaching brief/).tap();
  await expect(page.getByText(/"MOBILITY"/)).toBeVisible();
  await expect(page.getByRole('button', { name: /Send to Google/ })).toHaveCount(0);
  await page.getByRole('button', { name: /Create local draft/ }).tap();
  await expect(page.getByRole('heading', { name: 'Build strength' })).toBeVisible();
});

test('consent is optional and resets when the trainer leaves the preview', async ({ page }) => {
  await page.route('**/preview', async (route) => {
    const response = await route.fetch();
    await route.fulfill({ response, json: { ...(await response.json()), available: true } });
  });
  await assessment(page);
  await section(page, 'Review');
  await page.getByLabel(/I checked suitability/).check();
  const preview = page.getByRole('button', { name: /Preview AI sharing/ });
  await preview.tap();
  const send = page.getByRole('button', { name: /Send to Google/ });
  await expect(send).toBeDisabled();
  await page.getByLabel(/I showed this preview/).check();
  await expect(send).toBeEnabled();
  await page.getByRole('button', { name: /Back without sending/ }).tap();
  await section(page, 'Review');
  await preview.tap();
  await expect(send).toBeDisabled();
});

test('supplements require an opt-in and a fresh review when protein intake changes', async ({
  page,
}) => {
  await assessment(page);
  await generate(page);
  await page.getByText(/Optional supplements/).tap();
  await page.getByLabel(/Customer wants to discuss supplements/).check();
  const check = page.getByRole('button', { name: 'Check Prozis options' });
  await expect(check).toBeDisabled();
  const dietaryProtein = page.getByLabel(/Estimated protein from food/);
  await dietaryProtein.fill('90');
  await page.getByLabel(/Milk protein is suitable/).check();
  await page.getByLabel(/I checked product labels/).check();
  await check.tap();
  const whey = page.getByLabel(/Prozis 100% Real Whey/);
  await expect(whey).not.toBeChecked();
  await expect(page.getByLabel(/Prozis Creatine/)).toHaveCount(0);
  await whey.check();
  const share = page.getByLabel(/Include selected products/);
  await expect(share).not.toBeChecked();
  await share.check();
  await dietaryProtein.fill('130');
  await expect(share).toHaveCount(0);
  await check.tap();
  await expect(page.getByText(/No matching supplement/)).toBeVisible();
});

test('language choice survives a reload and applies to the draft and supplements', async ({
  page,
}) => {
  const member = await page.getByLabel(/Customer · adults/).inputValue();
  await page.reload();
  await expect(page.getByLabel('Language')).toHaveValue('en');
  await page.getByLabel(/Customer · adults/).selectOption(member);
  await assessment(page);
  await page.getByLabel('Language').selectOption('de-CH');
  await section(page, 'Geräte');
  await expect(page.getByLabel('fle-xx Hüfte')).toBeChecked();
  await section(page, 'Prüfen');
  await page.getByLabel(/Ich habe die Eignung/).check();
  await page.getByRole('button', { name: /Lokalen Entwurf erstellen/ }).tap();
  await expect(page.getByLabel('Steigerung').first()).toHaveValue(/Bewegungen/);
  await page.getByText(/Optionale Nahrungsergänzung/).tap();
  await page.getByLabel(/wünscht eine Beratung/).check();
  await page.getByLabel(/Das Ziel umfasst/).check();
  await page.getByLabel(/Ich habe Produktetiketten/).check();
  await page.getByRole('button', { name: 'Prozis-Optionen prüfen' }).tap();
  await expect(page.getByText(/Kreatinmonohydrat kann/)).toBeVisible();
  await page.getByLabel('Sprache').selectOption('en');
  await expect(page.getByText(/Plan language/)).toBeVisible();
  await expect(page.getByLabel('Progression').first()).toHaveValue(/Bewegungen/);
});

test('keeps unsaved intake in memory through a connection loss', async ({ page, context }) => {
  const goals = page.getByLabel('Training goals');
  await goals.fill('Build strength');
  await context.setOffline(true);
  await expect(page.getByRole('heading', { name: 'You’re offline' })).toBeVisible();
  await expect(goals).toBeHidden();
  await context.setOffline(false);
  await expect(goals).toHaveValue('Build strength');
});
