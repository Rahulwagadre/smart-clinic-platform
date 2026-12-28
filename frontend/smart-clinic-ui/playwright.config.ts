import { defineConfig } from "@playwright/test";

/** Needs PostgreSQL on port 5432 and a built API: `mvn package` in backend/smart-clinic-api. */
export default defineConfig({
  testDir: "e2e",
  timeout: 90_000,
  forbidOnly: !!process.env.CI,
  use: { baseURL: "http://localhost:5173", timezoneId: "Asia/Kolkata", trace: "retain-on-failure" },
  webServer: [
    {
      command: "java -jar ../../backend/smart-clinic-api/target/smart-clinic-api-0.0.1-SNAPSHOT.jar",
      env: { DEMO_ENABLED: "true" },
      url: "http://localhost:8080/health",
      timeout: 120_000,
      reuseExistingServer: !process.env.CI,
    },
    { command: "npm run dev", url: "http://localhost:5173", reuseExistingServer: !process.env.CI },
  ],
});
