// Saves a picture of the dashboard. Run it in frontend/smart-clinic-ui, which has Playwright.
import { readFileSync } from "node:fs";
import { createRequire } from "node:module";

const { chromium } = createRequire(`${process.cwd()}/package.json`)("@playwright/test");
const settings = readFileSync(new URL("../.env", import.meta.url), "utf8");
const password = settings.match(/^GRAFANA_PASSWORD=(.*)$/m)[1];

const browser = await chromium.launch();
const page = await browser.newPage({
  viewport: { width: 1600, height: 2250 },
  extraHTTPHeaders: { Authorization: `Basic ${Buffer.from(`admin:${password}`).toString("base64")}` },
});
await page.goto("http://127.0.0.1:3000/d/smart-clinic?kiosk&theme=light&from=now-15m&to=now");
await page.getByText("Services running").waitFor();
await page.waitForTimeout(8000);
await page.screenshot({ path: process.argv[2] });
await browser.close();
