export type Role = "CLINIC_ADMIN" | "RECEPTIONIST" | "DOCTOR";

export interface User {
  userId: string;
  name: string;
  email: string;
  role: Role;
  clinicId: string;
  clinicName: string;
  mustChangePassword: boolean;
}

export interface Session {
  token: string;
  user: User;
}

export interface Staff {
  id: string;
  name: string;
  email: string;
  role: Role;
  active: boolean;
}

export interface StaffPassword {
  staff: Staff;
  temporaryPassword: string;
}

export interface ClinicSettings {
  slotDurationMinutes: number;
  bufferTimeMinutes: number;
  timezone: string;
  today: string;
  lastBookingDate: string;
}

export interface Doctor {
  id: string;
  name: string;
  specialization: string;
  consultationFee: number;
  active: boolean;
}

export const DAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"] as const;
export type Day = (typeof DAYS)[number];

export interface Hours {
  dayOfWeek: Day;
  startTime: string;
  endTime: string;
  breakStart: string | null;
  breakEnd: string | null;
}

export interface Leave {
  id: string;
  fromDate: string;
  toDate: string;
}

export interface Slot {
  id: string;
  startTime: string;
  endTime: string;
  available: boolean;
}

export type Gender = "FEMALE" | "MALE" | "OTHER";

export interface PatientDetails {
  name: string;
  phone: string;
  dateOfBirth: string | null;
  gender: Gender | null;
  allergies: string | null;
}

export interface Patient extends PatientDetails {
  id: string;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export type AppointmentStatus = "BOOKED" | "CHECKED_IN" | "COMPLETED" | "CANCELLED" | "NO_SHOW";

export interface Appointment {
  id: string;
  date: string;
  startTime: string;
  endTime: string;
  status: AppointmentStatus;
  reason: string | null;
  consultationFee: number;
  doctorId: string;
  doctorName: string;
  patientId: string;
  patientName: string;
  patientPhone: string;
}
