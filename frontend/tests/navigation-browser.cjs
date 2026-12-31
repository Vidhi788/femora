// Run after npm run build with Chrome and playwright-core available.
const { chromium } = require("playwright-core");
const assert = require("node:assert/strict");

(async () => {
  const server = await (await import("vite")).preview({
    preview: { host: "127.0.0.1", port: 4221, strictPort: true },
  });
  let browser;
  try {
    browser = await chromium.launch({ channel: "chrome", headless: true });
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
    page.setDefaultTimeout(5000);
    const url = "http://127.0.0.1:4221/";
    await page.addInitScript(() => localStorage.setItem("femoraUser",
      JSON.stringify({ userId: 77, name: "Fixture", token: "fixture" })));
    await page.route("**/*", route => {
      const u = new URL(route.request().url());
      if (u.pathname.startsWith("/api/")) {
        return route.fulfill({ status: u.pathname === "/api/profile" ? 200 : 503, json: {} });
      }
      return u.host === "127.0.0.1:4221" ? route.continue() : route.abort();
    });
    await page.goto(url);
    const overview = () => page.locator(".dash-hero").waitFor();
    const doctor = () => page.getByRole("heading", { name: "Find a doctor" }).waitFor();
    const click = name => page.getByRole("button", { name, exact: true }).first().click();
    await overview();
    const length = await page.evaluate(() => history.length);
    await click("Find a doctor");
    await doctor();
    await page.goBack();
    await overview();
    await page.goForward();
    await doctor();
    await page.reload();
    await doctor();
    await click("Back to dashboard");
    await overview();
    await click("Community");
    await page.getByText("Community guidelines", { exact: true }).waitFor();
    await click("Find a doctor");
    await doctor();
    assert.equal(await page.evaluate(() => history.length), length + 1);
    await page.goBack();
    await overview();
    await click("Community");
    await page.goBack();
    await overview();
    await page.goForward();
    await page.getByText("Community guidelines", { exact: true }).waitFor();
    assert.equal(page.url(), url);
    console.log("Chrome dashboard history passed");
  } finally {
    await browser?.close();
    server.httpServer.close();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
