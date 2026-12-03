import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createRequire } from 'node:module';

const [, , guidePath] = process.argv;
if (!guidePath || process.argv.length !== 3) {
    throw new Error('Usage: node check-history-layout.mjs <task5-operator.txt>');
}

const guide = Object.fromEntries((await readFile(guidePath, 'utf8')).trim().split('\n')
    .map(line => line.split('=', 2)));
assert(guide.customer?.startsWith('history-passenger-') && guide.password && /^\d+$/.test(guide.card),
    'Use the disposable operator file created by runAudienceHistoryFixture');
const fixtureDate = /^\d{4}-\d{2}-\d{2}$/;
assert(fixtureDate.test(guide.firstDay) && fixtureDate.test(guide.lastDay),
    'The fixture operator file must give the seeded railway days');

const { chromium } = createRequire(import.meta.url)('playwright-core');
const origin = 'http://127.0.0.1:8765';
const width = 320;
const browser = await chromium.launch({ channel: 'chrome', headless: true });
try {
    const page = await browser.newPage({ viewport: { width, height: 568 } });
    await page.goto(`${origin}/customer`);
    await page.getByLabel('Username', { exact: true }).fill(guide.customer);
    await page.getByLabel('Password', { exact: true }).fill(guide.password);
    await page.getByRole('button', { name: 'Log in', exact: true }).click();
    await page.waitForURL(`${origin}/customer`);
    const range = new URLSearchParams({ period: 'custom', from: guide.firstDay, until: guide.lastDay });
    await page.goto(`${origin}/customer/cards/${guide.card}/history?${range}`);

    const table = page.locator('.history-table');
    await table.waitFor();
    assert(await table.locator('.history-cap-indicator .visually-hidden').count() > 0,
        'The fixture must include a capped charge');
    assert(await table.locator('.history-fare-indicator .visually-hidden').count() > 0,
        'The fixture must include a Travelcard extension');

    const checkWidth = async description => {
        const dimensions = await table.evaluate(element => {
            const panel = element.closest('.panel');
            const documentRoot = document.documentElement;
            return {
                client: documentRoot.clientWidth,
                scroll: documentRoot.scrollWidth,
                panelClient: panel.clientWidth,
                panelScroll: panel.scrollWidth,
            };
        });
        assert.equal(dimensions.client, width, description);
        assert(dimensions.scroll <= dimensions.client,
            `${description}: document scroll width ${dimensions.scroll} exceeds ${dimensions.client}`);
        assert(dimensions.panelScroll > dimensions.panelClient,
            `${description}: the table should still scroll within its panel`);
        console.log(description, dimensions);
    };

    await checkWidth('Populated history');
    await page.getByRole('button', { name: 'Show all charging detail', exact: true }).first().click();
    assert(await table.locator('.history-detail:visible').count() > 0,
        'Opening charging detail must expose detail rows');
    await checkWidth('Populated history with charging detail');
} finally {
    await browser.close();
}
