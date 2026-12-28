import type { AppointmentStatus, PaymentMethod, Role } from "./types";

export const formatTime = (time: string) => time.slice(0, 5);

/** Dates from the API have no time zone, so they are read and shown as UTC to keep the same day. */
export const formatDate = (date: string) =>
  new Date(`${date}T00:00:00Z`).toLocaleDateString("en-IN", {
    timeZone: "UTC",
    weekday: "short",
    day: "numeric",
    month: "short",
    year: "numeric",
  });

export const formatMoney = (amount: number) =>
  `₹${amount.toLocaleString("en-IN", { minimumFractionDigits: Number.isInteger(amount) ? 0 : 2 })}`;

export const ROLE_NAMES: Record<Role, string> = {
  CLINIC_ADMIN: "Admin",
  RECEPTIONIST: "Receptionist",
  DOCTOR: "Doctor",
};

export const STATUS_NAMES: Record<AppointmentStatus, string> = {
  BOOKED: "Booked",
  CHECKED_IN: "Checked in",
  COMPLETED: "Completed",
  CANCELLED: "Cancelled",
  NO_SHOW: "No-show",
};

export const PAYMENT_NAMES: Record<PaymentMethod, string> = { CASH: "Cash", UPI: "UPI", CARD: "Card" };

/** The first page after login. */
export const HOME_PAGES: Record<Role, string> = {
  CLINIC_ADMIN: "/dashboard",
  RECEPTIONIST: "/appointments",
  DOCTOR: "/queue",
};
