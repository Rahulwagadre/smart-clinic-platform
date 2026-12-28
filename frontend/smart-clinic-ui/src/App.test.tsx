import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import App from "./App";
import { createStore } from "./app/store";
import type { Appointment, Role, Session } from "./app/types";

const session = (role: Role = "CLINIC_ADMIN", mustChangePassword = false): Session => ({
  token: "token",
  user: { userId: "u1", name: "Asha", email: "admin@example.com", role, clinicId: "c1", clinicName: "City Clinic", mustChangePassword },
});
const settings = {
  slotDurationMinutes: 30, bufferTimeMinutes: 0, timezone: "Asia/Kolkata", today: "2030-01-07", lastBookingDate: "2030-01-21",
};
const doctor = { id: "d1", name: "Dr Rao", specialization: "General", consultationFee: 500, active: true };
const patient = { id: "p1", name: "Vikram Shah", phone: "9000000002", dateOfBirth: null, gender: null, allergies: null };
const appointment: Appointment = {
  id: "a1", date: "2030-01-07", startTime: "09:00:00", endTime: "09:30:00", status: "BOOKED", reason: "Fever",
  consultationFee: 500, doctorId: "d1", doctorName: "Dr Rao", patientId: "p1", patientName: "Vikram Shah", patientPhone: "9000000002",
};

type Reply = { status?: number; body?: unknown };
type Handler = Reply | ((request: Request) => Reply | Promise<Reply>);

/** Starts the app with a fake API. Keys look like "GET /doctors". Anything not listed answers 404. */
function start(handlers: Record<string, Handler>, path = "/") {
  const calls: string[] = [];
  vi.stubGlobal("fetch", async (request: Request) => {
    const key = `${request.method} ${new URL(request.url).pathname.replace("/api/v1", "")}`;
    calls.push(key);
    const handler = handlers[key] ?? { status: 404, body: { message: "Not found" } };
    const { status = 200, body } = typeof handler === "function" ? await handler(request) : handler;
    return new Response(body === undefined ? null : JSON.stringify(body), {
      status,
      headers: { "Content-Type": "application/json" },
    });
  });
  window.history.pushState({}, "", path);
  render(<App store={createStore()} />);
  return calls;
}

const loggedIn = (role?: Role) => ({
  "POST /auth/refresh": { body: session(role) },
  "GET /clinic-settings": { body: settings },
  "GET /doctors": { body: [doctor] },
  "GET /appointments": { body: [appointment] },
});
const loggedOut = { "POST /auth/refresh": { status: 401, body: { message: "Please log in again" } } };

afterEach(() => vi.unstubAllGlobals());

describe("login", () => {
  it("logs in, then logs out", async () => {
    start({ ...loggedIn(), ...loggedOut, "POST /auth/login": { body: session() }, "POST /auth/logout": { status: 204 } });

    await userEvent.type(await screen.findByLabelText("Email"), "admin@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "Password123");
    await userEvent.click(screen.getByRole("button", { name: "Log in" }));
    expect(await screen.findByText("Vikram Shah")).toBeVisible();

    await userEvent.click(screen.getByRole("button", { name: "Log out" }));
    expect(await screen.findByRole("heading", { name: "Log in" })).toBeVisible();
  });

  it("shows why a login failed", async () => {
    start({ "POST /auth/login": { status: 401, body: { message: "Wrong email or password" } } }, "/login");

    await userEvent.type(screen.getByLabelText("Email"), "admin@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "wrong-password");
    await userEvent.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Wrong email or password");
  });

  it("moves from a finished signup to login", async () => {
    start({ "POST /clinics": { status: 201, body: {} } }, "/signup");

    await userEvent.type(screen.getByLabelText("Clinic name"), "City Clinic");
    await userEvent.type(screen.getByLabelText("Admin email"), "admin@example.com");
    await userEvent.type(screen.getByLabelText(/^Password/), "Password123");
    await userEvent.type(screen.getByLabelText("Phone"), "9000000000");
    await userEvent.click(screen.getByRole("button", { name: "Register clinic" }));

    expect(await screen.findByText("Your clinic is ready. Please log in.")).toBeVisible();
    expect(screen.getByLabelText("Email")).toHaveValue("admin@example.com");
  });

  it("asks new staff to replace the temporary password first", async () => {
    start({ "POST /auth/refresh": { body: session("DOCTOR", true) } }, "/appointments");
    expect(await screen.findByRole("heading", { name: "Choose your own password" })).toBeVisible();
  });

  it("renews an expired token once and repeats the requests", async () => {
    let renewed = false;
    const expiring = (body: unknown) => () => (renewed ? { body } : { status: 401 });
    const calls = start({
      "POST /auth/login": { body: session() },
      "POST /auth/refresh": () => {
        renewed = true;
        return { body: session() };
      },
      "GET /clinic-settings": expiring(settings),
      "GET /doctors": expiring([doctor]),
      "GET /appointments": { body: [appointment] },
    }, "/login");

    await userEvent.type(screen.getByLabelText("Email"), "admin@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "Password123");
    await userEvent.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByText("Vikram Shah")).toBeVisible();
    expect(calls.filter((call) => call === "POST /auth/refresh")).toHaveLength(1);
  });
});

describe("appointments", () => {
  it("shows a doctor their day without front desk actions", async () => {
    start(loggedIn("DOCTOR"), "/staff");

    expect(await screen.findByRole("heading", { name: "My appointments" })).toBeVisible();
    expect(await screen.findByText("Vikram Shah")).toBeVisible();
    expect(screen.queryByRole("button", { name: "Check in" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Staff" })).not.toBeInTheDocument();
  });

  it("checks a patient in", async () => {
    let status = "BOOKED";
    start({
      ...loggedIn("RECEPTIONIST"),
      "GET /appointments": () => ({ body: [{ ...appointment, status }] }),
      "POST /appointments/a1/check-in": () => {
        status = "CHECKED_IN";
        return { body: { ...appointment, status } };
      },
    });

    await userEvent.click(await screen.findByRole("button", { name: "Check in" }));
    expect(await screen.findByText("Checked in")).toBeVisible();
    expect(screen.queryByRole("button", { name: "Move" })).not.toBeInTheDocument();
  });

  it("tells the receptionist when someone else took the slot, then books another", async () => {
    let taken = false;
    let booked: unknown;
    start({
      ...loggedIn("RECEPTIONIST"),
      "GET /patients": { body: { items: [patient], page: 0, size: 20, total: 1 } },
      "GET /doctors/d1/slots": () => ({
        body: [
          { id: "s1", startTime: "09:30:00", endTime: "10:00:00", available: !taken },
          { id: "s2", startTime: "10:00:00", endTime: "10:30:00", available: true },
        ],
      }),
      "POST /appointments": async (request) => {
        booked = await request.json();
        if (!taken) {
          taken = true;
          return { status: 409, body: { message: "This slot was just taken. Please choose another." } };
        }
        return { status: 201, body: appointment };
      },
    }, "/appointments/new");

    await userEvent.type(await screen.findByLabelText("Search by name or phone"), "Vik");
    await userEvent.click(await screen.findByRole("button", { name: /Vikram Shah/ }));
    await userEvent.selectOptions(await screen.findByLabelText("Doctor"), await screen.findByRole("option", { name: /Dr Rao/ }));
    await userEvent.click(await screen.findByRole("button", { name: "09:30" }));
    await userEvent.click(screen.getByRole("button", { name: "Book appointment" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("just taken");
    await vi.waitFor(() => expect(screen.getByRole("button", { name: "09:30" })).toBeDisabled());

    await userEvent.click(screen.getByRole("button", { name: "10:00" }));
    await userEvent.click(screen.getByRole("button", { name: "Book appointment" }));
    expect(await screen.findByRole("heading", { name: "Appointments" })).toBeVisible();
    expect(booked).toEqual({ slotId: "s2", patientId: "p1", reason: null });
  });
});

describe("staff", () => {
  it("shows the temporary password of a new staff member", async () => {
    const staff = { id: "s1", name: "Dr Rao", email: "rao@example.com", role: "DOCTOR", active: true };
    start({
      ...loggedIn(),
      "GET /staff": { body: [] },
      "POST /staff": { status: 201, body: { staff, temporaryPassword: "Temp12345678" } },
    }, "/staff");

    await userEvent.type(await screen.findByLabelText("Name"), "Dr Rao");
    await userEvent.type(screen.getByLabelText("Email"), "rao@example.com");
    await userEvent.click(screen.getByRole("button", { name: "Add staff member" }));

    expect(within(await screen.findByText(/Temporary password for/)).getByText("Temp12345678")).toBeVisible();
  });
});
