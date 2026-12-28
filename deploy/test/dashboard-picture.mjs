// Opens the dashboard, expects every panel to show something and saves a picture. Run it in frontend/smart-clinic-ui, which has Playwright.
import { readFileSync } from "node:fs";
import { createRequire } from "node:module";

const { chromium } = createRequire(`${process.cwd()}/package.json`)("@playwright/test");
const settings = readFileSync(new URL("../.env", import.meta.url), "utf8");
const password = settings.match(/^GRAFANA_PASSWORD=(.*)$/m)[1];

const browser = await chromium.launch();
const page = await browser.newPage({
  viewport: { width: 1600, height: 2600 },
  extraHTTPHeaders: { Authorization: `Basic ${Buffer.from(`admin:${password}`).toString("base64")}` },
});
await page.goto("http://127.0.0.1:3000/d/smart-clinic?kiosk&theme=light&from=now-15m&to=now");
await page.getByText("Services running").waitFor();
await page.waitForTimeout(8000);
await page.screenshot({ path: process.argv[2] });
console.log(await page.locator("body").innerText());
const empty = await page.getByText("No data", { exact: true }).count();
const broken = await page.getByTestId("data-testid Panel status error").count();
await browser.close();
if (empty + broken > 0) {
  console.error(`${empty} panels are empty and ${broken} show an error`);
  process.exit(1);
}
