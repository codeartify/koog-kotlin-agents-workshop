import { expect, test } from '@playwright/test';

test('offers home-screen installation and fits both tablet orientations', async ({ page }) => {
  await page.goto('/');
  const manifestUrl = await page.locator('link[rel=manifest]').getAttribute('href');
  const manifest = await (await page.request.get(manifestUrl!)).json();
  expect(manifest).toMatchObject({ display: 'standalone', start_url: '/', orientation: 'any' });
  for (const icon of manifest.icons) {
    const actual = await page.evaluate(async (src) => {
      const image = new Image();
      image.src = src;
      await image.decode();
      return image.width + 'x' + image.height;
    }, icon.src as string);
    expect(actual).toBe(icon.sizes);
  }
  await page.getByRole('button', { name: 'FitnessLab installieren' }).tap();
  const help = page.getByRole('dialog');
  await expect(help).toContainText('Zum Home-Bildschirm');
  await expect(help).toContainText('Zum Startbildschirm hinzufügen');
  await help.getByRole('button', { name: 'Schliessen' }).tap();
  const size = page.viewportSize()!;
  for (const viewport of [size, { width: size.height, height: size.width }]) {
    await page.setViewportSize(viewport);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
      viewport.width,
    );
  }
});

test('launches offline without serving cached customer data and returns when online', async ({
  page,
  context,
}) => {
  await page.goto('/');
  await page.evaluate(async () => {
    await navigator.serviceWorker.ready;
  });
  await page.reload();
  await expect(page.getByRole('heading', { name: 'Transformationspläne' })).toBeVisible();
  await page.evaluate(async () => {
    const response = await fetch('/api/transformations/members');
    if (!response.ok) throw new Error('Member service unavailable');
    await response.json();
  });
  await context.setOffline(true);
  await page.reload();
  await expect(page.getByRole('heading', { name: 'Du bist offline' })).toBeVisible();
  const cachedPrivateUrls = await page.evaluate(async () => {
    const requests = await Promise.all(
      (await caches.keys()).map(async (key) => (await caches.open(key)).keys()),
    );
    return requests
      .flat()
      .map((r) => r.url)
      .filter((url) => /\/api\/|\.pdf/i.test(url));
  });
  expect(cachedPrivateUrls).toEqual([]);
  const members = page.waitForResponse(
    (r) => r.url().endsWith('/api/transformations/members') && r.ok(),
  );
  await context.setOffline(false);
  await members;
  await expect(page.getByRole('heading', { name: 'Transformationspläne' })).toBeVisible();
});
