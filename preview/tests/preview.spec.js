const { chromium } = require('playwright');
const assert = require('node:assert');
const URL = 'file:///home/user/cf/preview/index.html';
const results = [];
const errors = [];
async function check(name, fn) {
  try { await fn(); results.push(['PASS', name]); }
  catch (e) { results.push(['FAIL', name + ' :: ' + String(e.message).split('\n')[0]]); }
}
(async () => {
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 400, height: 860 } });
  const page = await ctx.newPage();
  page.on('pageerror', e => errors.push('pageerror: ' + e.message));
  page.on('console', m => { if (m.type() === 'error') errors.push('console: ' + m.text()); });
  await page.goto(URL);
  const pts = async () => +(await page.textContent('#pts')).replace(/[^\d]/g, '');
  const vis = sel => page.locator(sel).isVisible();

  await check('1 full session earns points', async () => {
    await page.fill('#task', 'Algebra'); await page.fill('#tag', 'Math');
    await page.click('#presets .chip:has-text("15 min")');
    await page.click('#light');
    assert(await vis('#timer'), 'timer not visible');
    await page.selectOption('#speed', '300');
    await page.waitForSelector('text=Your candle burned down', { timeout: 8000 });
    const big = +(await page.textContent('#result .big')).replace(/[^\d]/g, '');
    assert(big > 0, 'points not > 0');
    await page.click('#result .stars button[data-r="4"]');
    assert.equal(await page.locator('#result .stars button.on').count(), 4);
    await page.click('#resDone');
    assert.equal(await pts(), big, 'badge != awarded');
    assert.equal(await page.evaluate(() => S.sessions[0].rating), 4);
  });

  const before = await pts();
  await check('2 strict mode blows out', async () => {
    await page.check('#strict');
    await page.click('#light');
    await page.evaluate(() => { const a = S.active; a.speedOffset = 300000; a.awaySince = a.startedAt + 100000; leave(); comeBack(); });
    await page.waitForSelector('text=The candle blew out', { timeout: 3000 });
    assert.equal(await pts(), before, 'points changed');
    assert(!(await page.locator('#result .big').count()), 'award shown');
    await page.click('#resDone');
  });

  await check('3 put it out early', async () => {
    await page.uncheck('#strict');
    await page.click('#light');
    await page.click('#endEarly'); await page.click('#reallyEnd');
    await page.waitForSelector('text=You put the candle out');
    assert.equal(await pts(), before);
    assert(!(await page.locator('#result .big').count()), 'award shown');
    await page.click('#resDone');
  });

  await check('4 reload resumes session', async () => {
    await page.click('#light');
    await page.reload();
    assert(await vis('#timer'), 'timer not visible after reload');
    assert(await page.evaluate(() => !!S.active));
    // clean up
    await page.click('#endEarly'); await page.click('#reallyEnd'); await page.click('#resDone');
  });

  await check('5 insights', async () => {
    await page.click('nav button[data-t=insights]');
    for (const k of ['WEEK', 'MONTH', 'YEAR', 'CUSTOM']) {
      await page.click(`#rangeKinds button[data-k=${k}]`);
      const l1 = await page.textContent('#rangeLabel');
      await page.click('#prev'); const l2 = await page.textContent('#rangeLabel');
      assert.notEqual(l1, l2, k + ' prev label unchanged');
      await page.click('#next'); await page.click('#next'); const l3 = await page.textContent('#rangeLabel');
      assert.notEqual(l3, l1, k + ' next label unchanged');
      await page.click('#prev');
    }
    await page.click('#rangeKinds button[data-k=WEEK]');
    assert.equal(await page.locator('#heat .hrow:not(.axis)').count(), 7);
    // with sample data too
    await page.evaluate(() => { localStorage.clear(); });
    await page.reload(); await page.click('nav button[data-t=insights]');
    await page.click('#sample');
    for (const k of ['WEEK', 'MONTH', 'YEAR', 'CUSTOM']) {
      await page.click(`#rangeKinds button[data-k=${k}]`);
      await page.click('#prev');
      const t = await page.innerText('#app');
      assert(!/NaN|undefined/.test(t), `NaN/undefined in ${k}: ` + (t.match(/.{20}(NaN|undefined).{20}/s) || [''])[0]);
      assert.equal(await page.locator('#heat .hrow:not(.axis)').count(), 7);
      await page.click('#next');
    }
    await page.click('#rangeKinds button[data-k=MONTH]');
    await page.screenshot({ path: '/tmp/preview-shots/insights.png', fullPage: true });
  });

  await check('6 candle unlock', async () => {
    await page.evaluate(() => { S.earned = 160; S.spent = 0; S.owned = ['ivory', 'beeswax']; save(); });
    await page.click('nav button[data-t=candles]');
    const lav = page.locator('.ccard', { hasText: 'Lavender Jar' }).locator('button');
    const mid = page.locator('.ccard', { hasText: 'Midnight Taper' }).locator('button');
    assert(await mid.isDisabled(), 'midnight should be disabled');
    assert(!(await lav.isDisabled()), 'lavender should be enabled');
    await lav.click();
    assert.equal(await pts(), 10);
    assert.equal(await page.evaluate(() => S.spent), 150);
    assert(await page.locator('.ccard', { hasText: 'Lavender Jar' }).locator('button').isDisabled(), 'selected stays disabled');
  });

  await check('7 shop hidden', async () => {
    assert(!(await vis('nav button[data-t=shop]')));
  });

  // screenshot of running candle ~50%
  // Leaving the page saves state on visibilitychange, so reset after the reload too.
  await page.evaluate(() => { localStorage.clear(); });
  await page.reload();
  await page.evaluate(() => { S = defaults(); save(); renderFocus(); $('#result').hidden = true; });
  await page.click('#presets .chip:has-text("25 min")');
  await page.fill('#task', 'Screenshot task');
  await page.click('#light');
  await page.evaluate(() => { S.active.speedOffset = 0.5 * 25 * 60000; });
  await page.waitForTimeout(2000);
  await page.screenshot({ path: '/tmp/preview-shots/running50.png', fullPage: true });

  await check('no page/console errors', async () => { assert.equal(errors.length, 0, errors.join(' | ')); });
  await browser.close();
  for (const [s, n] of results) console.log(s, n);
  process.exit(results.some(r => r[0] === 'FAIL') ? 1 : 0);
})().catch(e => { console.error(e); process.exit(1); });
