import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // The website and the API share one address, so the login cookie works without extra setup.
    proxy: { "/api": "http://localhost:8080" },
  },
  test: {
    include: ["src/**/*.test.tsx"],
    environment: "jsdom",
    setupFiles: "./src/test/setup.ts",
  },
});
