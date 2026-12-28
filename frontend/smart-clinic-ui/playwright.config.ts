import { defineConfig } from "@playwright/test";

const service = (name: string, port: number) => ({
  command: `java -Xmx256m -jar ../../backend/${name}/target/${name}-0.0.1-SNAPSHOT.jar`,
  env: { DEMO_ENABLED: "true" },
  url: `http://localhost:${port}/health`,
  timeout: 120_000,
  reuseExistingServer: !process.env.CI,
});

/** Needs `docker compose up -d` in the main folder and built services: `./mvnw package` in backend. */
export default defineConfig({
  testDir: "e2e",
  timeout: 90_000,
  forbidOnly: !!process.env.CI,
  use: { baseURL: "http://localhost:5173", timezoneId: "Asia/Kolkata", trace: "retain-on-failure" },
  webServer: [
    service("identity-service", 8085),
    service("scheduling-service", 8081),
    service("notification-service", 8082),
    service("billing-service", 8083),
    service("patient-service", 8084),
    service("gateway", 8080),
    { command: "npm run dev", url: "http://localhost:5173", reuseExistingServer: !process.env.CI },
  ],
});
