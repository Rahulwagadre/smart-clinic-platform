import { expect, test, type Browser, type Page } from "@playwright/test";

const PASSWORD = "Password123";
const unique = Date.now();
const adminEmail = `admin${unique}@example.com`;

/**
 * The full demo run: a clinic signs up, books a patient, treats them and takes the payment.
 * It books a slot today, so it cannot pass in the last ten minutes before midnight in India.
 */
test("a patient goes from booking to paid invoice", async ({ page: admin, browser }) => {
  await admin.goto("/signup");
  await admin.getByLabel("Clinic name").fill("Sunrise Clinic");
  await admin.getByLabel("Admin email").fill(adminEmail);
  await admin.getByLabel(/^Password/).fill(PASSWORD);
  await admin.getByLabel("Phone").fill("9000000000");
  await admin.getByRole("button", { name: "Register clinic" }).click();
  await expect(admin.getByText("Your clinic is ready")).toBeVisible();
  await admin.getByLabel("Password").fill(PASSWORD);
  await admin.getByRole("button", { name: "Log in" }).click();
  await expect(admin.getByRole("heading", { name: "Dashboard" })).toBeVisible();

  const doctorPassword = await addStaff(admin, "Dr Meera Rao", `doctor${unique}@example.com`, "DOCTOR");
  const deskPassword = await addStaff(admin, "Kiran Desk", `desk${unique}@example.com`, "RECEPTIONIST");
  await setUpDoctor(admin);

  const desk = await firstLogin(browser, `desk${unique}@example.com`, deskPassword);
  const doctor = await firstLogin(browser, `doctor${unique}@example.com`, doctorPassword);
  await expect(doctor.getByText("Nobody is waiting")).toBeVisible();

  await test.step("The receptionist adds a patient, books an open slot and checks them in", async () => {
    await desk.getByRole("link", { name: "Book appointment" }).click();
    await desk.getByRole("button", { name: "Add new patient" }).click();
    await desk.getByLabel("Patient name").fill("Vikram Shah");
    await desk.getByLabel("Phone").fill("9111111111");
    await desk.getByLabel("Allergies (optional)").fill("Penicillin");
    await desk.getByRole("button", { name: "Save patient" }).click();
    await desk.getByLabel("Doctor").selectOption({ label: "Dr Meera Rao (Cardiology)" });
    await desk.locator("fieldset button:enabled").first().click();
    await desk.getByLabel("Reason for the visit (optional)").fill("Fever");
    await desk.getByRole("button", { name: "Book appointment" }).click();
    await desk.getByRole("button", { name: "Check in" }).click();
    await expect(desk.getByText("Checked in")).toBeVisible();
  });

  await test.step("The doctor writes a note and prescription and completes the visit", async () => {
    await doctor.reload();
    await doctor.getByRole("link", { name: "Open visit of Vikram Shah" }).click();
    await expect(doctor.getByText("Allergies: Penicillin")).toBeVisible();
    await doctor.getByLabel("Temperature (°F)").fill("101.2");
    await doctor.getByLabel("Diagnosis").fill("Viral fever");
    await doctor.getByRole("button", { name: "Add medicine" }).click();
    await doctor.getByLabel("Medicine", { exact: true }).fill("Paracetamol 500 mg");
    await doctor.getByLabel("How often").fill("3 times a day");
    await doctor.getByLabel("Days").fill("3");
    doctor.once("dialog", (dialog) => dialog.accept());
    await doctor.getByRole("button", { name: "Complete visit" }).click();
    await expect(doctor.getByText("Visit completed.")).toBeVisible();

    await doctor.emulateMedia({ media: "print" });
    await expect(doctor.getByRole("article")).toContainText("Paracetamol 500 mg, 3 times a day, 3 days");
    await expect(doctor.getByRole("button", { name: "Log out" })).toBeHidden();
  });

  await test.step("The invoice appears by itself, and the receptionist takes the payment", async () => {
    await desk.getByRole("link", { name: "Invoices" }).click();
    await desk.getByRole("link", { name: "No. 1" }).click();
    await desk.getByLabel("Description").fill("Dressing");
    await desk.getByLabel("Amount (₹)").fill("150");
    await desk.getByRole("button", { name: "Add charge" }).click();
    await desk.getByLabel("Paid by").selectOption("UPI");
    await desk.getByRole("button", { name: "Mark ₹750 as paid" }).click();
    await expect(desk.getByText(/Paid by UPI/)).toBeVisible();
  });

  await test.step("The admin sees the visit, the money and an alert", async () => {
    await admin.goto("/");
    await expect(figure(admin, "Completed")).toHaveText("1");
    await expect(figure(admin, "New patients")).toHaveText("1");
    await expect(figure(admin, "Money received")).toHaveText("₹750");
    // Alerts travel through Kafka, so they arrive a moment later.
    await expect(async () => {
      await admin.reload();
      await admin.getByText("Alerts").click();
      await admin.getByRole("button", { name: /Vikram Shah paid ₹750/ }).click({ timeout: 1_000 });
    }).toPass();
    await expect(admin.getByRole("heading", { name: "Invoice 1" })).toBeVisible();
  });
});

test("a visitor enters both sample clinics with one click", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("button", { name: "Doctor at Sunrise Family Clinic" }).click();
  await expect(page.getByRole("link", { name: /^Open visit/ })).toHaveCount(2);
  await page.getByRole("link", { name: /^Open visit/ }).first().click();
  await expect(page.getByRole("heading", { name: "Vitals" })).toBeVisible();
  await page.getByRole("button", { name: "Log out" }).click();

  await page.getByRole("button", { name: "Admin at Lakeside Dental Care" }).click();
  await expect(figure(page, "Checked in")).toHaveText("2");
  await expect(figure(page, "Money received")).toHaveText(/₹[1-9]/);
  await page.getByRole("link", { name: "Doctors" }).click();
  await expect(page.getByRole("cell", { name: "Dr Nikhil Shetty", exact: true })).toBeVisible();
  await expect(page.getByText("Dr Meera Rao")).toHaveCount(0);
});

const figure = (page: Page, label: string) =>
  page.locator("dl > div").filter({ has: page.getByText(label, { exact: true }) }).locator("dd");

async function addStaff(admin: Page, name: string, email: string, role: string): Promise<string> {
  await admin.getByRole("link", { name: "Staff", exact: true }).click();
  await admin.getByLabel("Name").fill(name);
  await admin.getByLabel("Email").fill(email);
  await admin.getByLabel("Role").selectOption(role);
  await admin.getByRole("button", { name: "Add staff member" }).click();
  await expect(admin.getByRole("status")).toContainText(email);
  return admin.getByRole("status").locator("code").innerText();
}

/** Open around the clock with short slots, so a slot is free whenever this test runs. */
async function setUpDoctor(admin: Page) {
  await admin.getByRole("link", { name: "Settings" }).click();
  await admin.getByLabel("Appointment length (minutes)").fill("5");
  await admin.getByRole("button", { name: "Save settings" }).click();
  await expect(admin.getByText("Settings saved.")).toBeVisible();

  await admin.getByRole("link", { name: "Doctors" }).click();
  await admin.getByRole("link", { name: /Set hours and leave/ }).click();
  await admin.getByLabel("Specialization").fill("Cardiology");
  await admin.getByLabel("Consultation fee (₹)").fill("600");
  await admin.getByRole("button", { name: "Save profile" }).click();
  await expect(admin.getByText("Profile saved.")).toBeVisible();

  const today = new Intl.DateTimeFormat("en-US", { weekday: "long", timeZone: "Asia/Kolkata" }).format();
  await admin.getByLabel(`${today} from`, { exact: true }).fill("00:00");
  await admin.getByLabel(`${today} to`, { exact: true }).fill("23:59");
  await admin.getByRole("button", { name: `Save ${today}` }).click();
  await expect(admin.getByRole("button", { name: `Make ${today} a day off` })).toBeVisible();
}

/** Each person uses their own browser window. */
async function firstLogin(browser: Browser, email: string, temporaryPassword: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await page.goto("/login");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(temporaryPassword);
  await page.getByRole("button", { name: "Log in" }).click();
  await page.getByLabel("Temporary password").fill(temporaryPassword);
  await page.getByLabel(/^New password/).fill(PASSWORD);
  await page.getByRole("button", { name: "Save password" }).click();
  await expect(page.getByRole("button", { name: "Log out" })).toBeVisible();
  return page;
}
