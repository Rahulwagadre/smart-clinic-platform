import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import App from "./App";
import { login, signup } from "./api/authApi";
import { getDoctors } from "./api/doctorApi";
import { saveSession } from "./auth/session";

vi.mock("./api/authApi");
vi.mock("./api/doctorApi");

const session = {
  token: "token",
  user: { role: "CLINIC_ADMIN", clinicName: "City Clinic", email: "admin@example.com" },
};

const apiError = (status, data) => ({ response: { status, data } });

describe("App", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    getDoctors.mockResolvedValue({ data: [] });
  });

  it("shows the login page at the start", () => {
    render(<App />);
    expect(screen.getByRole("heading", { name: "Log in" })).toBeVisible();
  });

  it("opens the dashboard after login and returns to login after logout", async () => {
    login.mockResolvedValue({ data: session });
    render(<App />);

    await userEvent.type(screen.getByLabelText("Email"), "admin@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "Password123");
    await userEvent.click(screen.getByRole("button", { name: "Log in" }));
    expect(await screen.findByRole("heading", { name: "City Clinic" })).toBeVisible();

    await userEvent.click(screen.getByRole("button", { name: "Log out" }));
    expect(await screen.findByRole("heading", { name: "Log in" })).toBeVisible();
  });

  it("shows why a login failed", async () => {
    login.mockRejectedValue(apiError(401, { message: "Wrong email or password" }));
    render(<App />);

    await userEvent.type(screen.getByLabelText("Email"), "admin@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "wrong-password");
    await userEvent.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Wrong email or password");
  });

  it("moves from a finished signup to login", async () => {
    signup.mockResolvedValue({});
    window.history.pushState({}, "", "/signup");
    render(<App />);

    await userEvent.type(screen.getByLabelText("Clinic name"), "City Clinic");
    await userEvent.type(screen.getByLabelText("Admin email"), "admin@example.com");
    await userEvent.type(screen.getByLabelText(/^Password/), "Password123");
    await userEvent.type(screen.getByLabelText("Phone"), "9000000000");
    await userEvent.click(screen.getByRole("button", { name: "Register clinic" }));

    expect(await screen.findByText("Your clinic is ready. Please log in.")).toBeVisible();
    expect(screen.getByLabelText("Email")).toHaveValue("admin@example.com");
  });

  it("keeps visitors and other roles out of the admin dashboard", () => {
    window.history.pushState({}, "", "/dashboard");
    const { unmount } = render(<App />);
    expect(screen.getByRole("heading", { name: "Log in" })).toBeVisible();
    unmount();

    saveSession({ ...session, user: { ...session.user, role: "DOCTOR" } });
    window.history.pushState({}, "", "/dashboard");
    render(<App />);
    expect(screen.getByRole("heading", { name: "No access" })).toBeVisible();
  });
});
