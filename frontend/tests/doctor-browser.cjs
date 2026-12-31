// Run after npm run build with Chrome and playwright-core available.
const { chromium } = require("playwright-core");
const assert = require("node:assert/strict");

(async () => {
  const server = await (await import("vite")).preview({
    preview: { host: "127.0.0.1", port: 4223, strictPort: true },
  });
  let browser;
  try {
    browser = await chromium.launch({ channel: "chrome", headless: true });
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
    page.setDefaultTimeout(5000);
    const url = "http://127.0.0.1:4223/";
    await page.addInitScript(() => localStorage.setItem("femoraUser",
      JSON.stringify({ userId: 77, name: "Fixture", token: "fixture" })));
    await page.route("**/*", route => {
      const u = new URL(route.request().url());
      if (u.pathname.startsWith("/api/")) {
        return route.fulfill({ status: u.pathname === "/api/profile" ? 200 : 503, json: {} });
      }
      return u.host === "127.0.0.1:4223" ? route.continue() : route.abort();
    });
    await page.goto(url);
    const overview = () => page.locator(".dash-hero").waitFor();
    const doctor = () => page.getByRole("heading", { name: "Find a doctor" }).waitFor();
    const click = name => page.getByRole("button", { name, exact: true }).first().click();
    await overview();

    await click("Find a doctor");
    await doctor();

    await page.route("https://photon.komoot.io/**", route => route.fulfill({json:{features:[
      {geometry:{coordinates:[72.86,22.7]},properties:{name:"Nadiad",state:"Gujarat"}}
    ]}}));
    let request;
    await page.route("**/api/hospitals?*", route => {
      request = new URL(route.request().url());
      if (request.searchParams.get("pharmacies")==="true")
        return route.fulfill({json:{centerLat:22.7,centerLng:72.86,results:[
          {id:"3",name:"City Pharmacy",type:"Pharmacy",latitude:22.72,longitude:72.86,distanceKm:2.2}
        ]}});
      return route.fulfill({json:{centerLat:22.7,centerLng:72.86,results:[
        {id:"1",name:"Maternity Hospital",womenHealthMatch:true,latitude:22.71,longitude:72.86,distanceKm:1.1},
        {id:"2",name:"City Hospital",womenHealthMatch:false,latitude:22.72,longitude:72.86,distanceKm:2.2}
      ]}});
    });
    const input=page.getByRole("combobox");
    await input.fill("Nadi");
    await page.getByRole("option").waitFor();
    await input.press("ArrowDown");
    await input.press("Enter");
    await page.locator(".doc-card").first().waitFor();
    assert.equal(request.searchParams.get("lat"),"22.7");
    assert.equal(await page.locator(".doc-card").count(),2);
    const compare = "Calculate distance from my location";
    const distance = page.locator(".doc-dist").first();
    assert.equal(await distance.textContent(),"1.1 km from search point");
    await page.evaluate(() => Object.defineProperty(navigator.geolocation, "getCurrentPosition",
      {configurable:true,value:(_,deny)=>deny()}));
    await click(compare);
    await page.getByRole("alert").waitFor();
    assert.equal(await distance.textContent(),"1.1 km from search point");
    await page.evaluate(() => Object.defineProperty(navigator.geolocation, "getCurrentPosition",
      {value:cb=>cb({coords:{latitude:22.73,longitude:72.86}})}));
    await click(compare);
    await page.locator(".doc-device-marker").waitFor();
    await click("Centre on me");
    for (const width of [390, 1280]) {
      await page.setViewportSize({ width, height: 920 });
      await page.waitForTimeout(300);
      assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), width);
      assert.ok(await page.locator(".doc-device-marker").isVisible());
      if (process.env.MAP_SCREENSHOTS) {
        await page.evaluate(() => window.scrollTo(0,0));
        await page.screenshot({path:require("node:path").join(process.env.TEMP, "femora-map-"+width+".png")});
      }
    }
    assert.equal(await distance.textContent(),"1.1 km from your location");
    assert.equal(await page.locator(".doc-card h2").first().textContent(),"City Hospital");
    await click("Use search point again");
    await click("Women"+String.fromCharCode(8217)+"s health (1)");
    assert.equal(await page.locator(".doc-card").count(),1);
    await click("All results (2)");
    await click("Pharmacies only");
    await page.getByText("City Pharmacy",{exact:true}).first().waitFor();
    assert.equal(request.searchParams.get("lat"),"22.7");
    assert.equal(await page.locator(".doc-card").count(),1);
    await click(compare);
    assert.equal(await distance.textContent(),"1.1 km from your location");
    await click("Hospitals and clinics");
    await page.getByText("All results (2)").waitFor();
    await input.fill("Nadiad");
    await page.getByRole("option").click();
    await page.locator(".doc-card").first().waitFor();
    await input.fill("387001");
    await input.press("Enter");
    await page.locator(".doc-card").first().waitFor();
    assert.equal(request.searchParams.get("q"),"387001");
    await page.route("https://photon.komoot.io/**", route => route.fulfill({json:{features:[
      {geometry:{coordinates:[70.33,21.25]},properties:{name:"Junagadh",type:"county"}},
      {geometry:{coordinates:[70.45,21.52]},properties:{name:"Junagadh",type:"city"}}
    ]}}));
    await input.fill("Junagadh");
    await page.getByRole("option").first().waitFor();
    assert.match(await page.getByRole("option").first().textContent(),/City/);
    await click("Use my location");
    await page.locator(".doc-device-marker").waitFor();
    assert.equal(request.searchParams.get("lat"),"22.73");
    console.log("Doctor search browser test passed");
  } finally {
    await browser?.close();
    server.httpServer.close();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
