// Run after npm run build with Chrome and playwright-core available.
const { chromium } = require("playwright-core");
const assert = require("node:assert/strict");

(async () => {
  const server = await (await import("vite")).preview({
    preview: { host: "127.0.0.1", port: 4228, strictPort: true },
  });
  let browser;
  try {
    browser = await chromium.launch({ channel: "chrome", headless: true });
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
    page.setDefaultTimeout(5000);
    const url = "http://127.0.0.1:4228/";
    await page.addInitScript(() => localStorage.setItem("femoraUser",
      JSON.stringify({ userId: 77, name: "Fixture", token: "fixture" })));
    await page.route("**/*", route => {
      const u = new URL(route.request().url());
      if (u.pathname.startsWith("/api/")) {
        return route.fulfill({ status: u.pathname === "/api/profile" ? 200 : 503, json: {} });
      }
      return u.host === "127.0.0.1:4228" ? route.continue() : route.abort();
    });
    const seed = require("node:fs").readFileSync("../backend/backend/src/main/java/com/femora/backend/yoga/YogaDataSeeder.java","utf8");
    const poses = Array.from(seed.matchAll(/add\("([^"]+)", "([^"]+)", "(\w+)", "(\w+)", (\d+), "[^"]+",\s*"([^"]+)",\s*"([^"]+)",\s*"([^"]+)", "([^"]+)"\);/g),
      ([,name,sanskritName,category,chakra,durationMinutes,benefit,steps,breathing,caution],id) =>
        ({id,name,sanskritName,category,chakra,durationMinutes,benefit,steps,breathing,caution}));
    assert.equal(poses.length,21);
    await page.route("**/api/yoga?*",route=>route.fulfill({json:poses.filter(p=>p.category===new URL(route.request().url()).searchParams.get("category"))}));
    await page.goto(url);
    await page.locator(".dash-hero").waitFor();
    for (const category of ["period-pain","menopause","pcos"]) {
      await page.evaluate(category=>{
        history.pushState({femora:{page:"yoga-"+category}},"");
        window.dispatchEvent(new PopStateEvent("popstate"));
      },category);
      const cards=page.locator(".pose-card");
      await cards.first().waitFor();
      assert.equal(await cards.count(),7);
      assert.equal(await page.locator(".pose-card:has(.pose-photo)").count(),7);
      for(const width of [1440,390]){
        await page.setViewportSize({width,height:900});
        await page.evaluate(async()=>{
          for(const el of document.querySelectorAll(".pose-photo")){
            const img=new Image();
            img.src=getComputedStyle(el).backgroundImage.slice(5,-2);
            await img.decode();
          }
        });
        const first = cards.first();
        const flip = first.getByRole("button");
        const height = (await first.boundingBox()).height;
        await flip.click();
        await first.getByRole("list").waitFor();
        const waitForFlip = () => first.evaluate(c=>Promise.all(c.getAnimations({subtree:true})
          .filter(a=>a.transitionProperty==="transform").map(a=>a.finished)));
        await waitForFlip();
        const gradient = await first.locator(".pose-guide").evaluate(el=>getComputedStyle(el).backgroundImage);
        assert.ok(gradient.includes({"period-pain":"255, 201, 212",pcos:"196, 239, 211",menopause:"194, 240, 248"}[category]));
        assert.equal(await first.locator(".pose-guide").evaluate(el=>new DOMMatrix(getComputedStyle(el).transform).m11),1);
        assert.equal(await flip.getAttribute("aria-expanded"),"true");
        assert.equal((await first.boundingBox()).height,height);
        assert.ok(await cards.evaluateAll(list=>list.every(c=>c.scrollWidth<=c.clientWidth+1 && c.getBoundingClientRect().right<=innerWidth)));
        await flip.press("Enter");
        assert.equal(await flip.getAttribute("aria-expanded"),"false");
        await waitForFlip();
        if(process.env.YOGA_SCREENSHOTS && category==="period-pain"){
          await page.evaluate(()=>window.scrollTo(0,0));
          await page.screenshot({path:require("node:path").join(process.env.TEMP,"yoga-"+width+".png")});
        }
      }
      await page.getByRole("button",{name:"Root",exact:true}).click();
      assert.equal(await cards.count(),1);
    }
    console.log("All 21 poses passed");
  } finally {
    await browser?.close();
    server.httpServer.close();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
