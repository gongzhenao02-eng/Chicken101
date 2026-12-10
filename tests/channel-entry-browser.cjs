// Run after building the JAR. Requires Node 20+ and Playwright with Chromium or Edge.
const assert = require('node:assert/strict');
const fs = require('node:fs/promises');
const http = require('node:http');
const os = require('node:os');
const path = require('node:path');
const { spawn } = require('node:child_process');
const { once } = require('node:events');
const { chromium } = require('playwright');

async function run() {
  const home = await fs.mkdtemp(path.join(os.tmpdir(), 'dku-channel-browser-'));
  const fixture = http.createServer((req, res) => {
    res.writeHead(200, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('测试讨论入口');
  });
  let browser, portal;
  try {
    fixture.listen(0, '127.0.0.1');
    await once(fixture, 'listening');
    const origin = 'http://127.0.0.1:' + fixture.address().port;
    await fs.mkdir(path.join(home, '.dku-explorer'));
    await fs.writeFile(path.join(home, '.dku-explorer', 'channel-links.properties'),
      'origin=' + origin + '\npoint.south-gate-space=/topics/23\nclub.heart=/topics/23\n');
    const java = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
    const classPath = ['dist/DKU-Online.jar', 'build/tests'].map(p => path.resolve(p)).join(path.delimiter);
    portal = spawn(java, ['-Duser.home=' + home, '-cp', classPath, 'ChannelEntryTest', '--serve'],
      { stdio: ['pipe', 'pipe', 'inherit'], windowsHide: true });
    const [line] = await Promise.race([
      once(portal.stdout, 'data'), once(portal, 'exit').then(() => { throw Error('Portal exited before startup'); })
    ]);
    const entry = line.toString().trim();
    browser = await chromium.launch({ channel: process.env.DKU_TEST_BROWSER || undefined });
    const desktop = await browser.newContext();
    const mobile = await browser.newContext({ viewport: { width: 360, height: 740 }, isMobile: true, hasTouch: true });
    const first = await desktop.newPage(), second = await mobile.newPage();
    await Promise.all([first.goto(entry), second.goto(entry)]);
    await first.keyboard.press('Tab');
    assert.equal(await first.locator(':focus').textContent(), '问组织者');
    await first.keyboard.press('Enter');
    await first.waitForURL(origin + '/topics/23');
    const search = second.getByRole('searchbox');
    await search.fill('不存在');
    await second.getByRole('button', { name: '清除搜索' }).click();
    assert.equal(await search.evaluate(input => input === document.activeElement), true);
    await search.fill('图书馆');
    await second.locator('#links li:visible a').click();
    await second.getByRole('link', { name: '返回南门 Orbital' }).click();
    assert.equal(await second.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), true);
    await second.goto(new URL('/campus/go/club:heart', entry).href);
    assert.equal(second.url(), first.url());
    console.log('PASS: two isolated browser contexts, keyboard planet, 360px search and return, shared fixture URL');
  } finally {
    if (browser) await browser.close();
    if (portal && portal.exitCode === null) {
      const stopped = once(portal, 'exit');
      portal.stdin.end('\n');
      await stopped;
    }
    fixture.close();
    await fs.rm(home, { recursive: true, force: true });
  }
}
run().catch(error => { console.error(error); process.exitCode = 1; });
