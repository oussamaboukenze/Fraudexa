const { defineConfig } = require("@playwright/test");
const path = require("node:path");

const java = process.env.JAVA_HOME
  ? path.join(process.env.JAVA_HOME, "bin", process.platform === "win32" ? "java.exe" : "java")
  : "java";
const port = Number(process.env.WEB_TEST_PORT || 18082);
if (!Number.isInteger(port) || port < 1024 || port > 65535) {
  throw new Error("WEB_TEST_PORT doit être un port compris entre 1024 et 65535.");
}

module.exports = defineConfig({
  testDir: "tests/web",
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: "list",
  use: {
    baseURL: `http://127.0.0.1:${port}`,
    browserName: "chromium",
    headless: true,
    trace: "off",
    screenshot: "only-on-failure"
  },
  projects: [
    { name: "ordinateur", use: { viewport: { width: 1440, height: 1000 } } },
    { name: "mobile", use: { viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true } }
  ],
  webServer: {
    command: `"${java}" -jar target/fraudexa-0.1.0-SNAPSHOT.jar --server.address=127.0.0.1 --server.port=${port} --spring.datasource.url=jdbc:h2:mem:tests-web --fraudexa.modele.url= --fraudexa.limites.analyses-par-minute=1000 --fraudexa.limites.avis-par-minute=1000`,
    url: `http://127.0.0.1:${port}/actuator/health`,
    reuseExistingServer: false,
    timeout: 60000
  }
});
