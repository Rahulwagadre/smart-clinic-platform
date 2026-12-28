import {
  createApi,
  fetchBaseQuery,
  type BaseQueryFn,
  type FetchArgs,
  type FetchBaseQueryError,
} from "@reduxjs/toolkit/query/react";
import { sessionEnded, sessionStarted } from "../features/auth/sessionSlice";
import type { RootState } from "./store";
import type {
  Appointment,
  ClinicSettings,
  Day,
  Doctor,
  Hours,
  Leave,
  Page,
  Patient,
  PatientDetails,
  Role,
  Session,
  Slot,
  Staff,
  StaffPassword,
} from "./types";

const send = fetchBaseQuery({
  baseUrl: `${window.location.origin}/api/v1`,
  prepareHeaders: (headers, { getState }) => {
    const { token } = (getState() as RootState).session;
    if (token) headers.set("Authorization", `Bearer ${token}`);
  },
});

let renewal: Promise<boolean> | null = null;

/** Access tokens last 15 minutes. When one runs out, get a new one and repeat the request once. */
const sendAndRenew: BaseQueryFn<string | FetchArgs, unknown, FetchBaseQueryError> = async (args, store, options) => {
  const result = await send(args, store, options);
  const loggedIn = (store.getState() as RootState).session.token !== null;
  if (result.error?.status !== 401 || !loggedIn) return result;

  // Several requests can fail together. They share one renewal.
  renewal ??= renew(store, options).finally(() => {
    renewal = null;
  });
  return (await renewal) ? send(args, store, options) : result;
};

const renew = async (...[store, options]: [Parameters<typeof send>[1], Parameters<typeof send>[2]]) => {
  const result = await send({ url: "/auth/refresh", method: "POST" }, store, options);
  if (result.data) {
    store.dispatch(sessionStarted(result.data as Session));
    return true;
  }
  if (result.error?.status === 401) store.dispatch(sessionEnded());
  return false;
};

const post = (url: string, body?: unknown) => ({ url, method: "POST", body });
const put = (url: string, body: unknown) => ({ url, method: "PUT", body });
const remove = (url: string) => ({ url, method: "DELETE" });

export interface HoursInput {
  startTime: string;
  endTime: string;
  breakStart: string | null;
  breakEnd: string | null;
}

export const api = createApi({
  baseQuery: sendAndRenew,
  tagTypes: ["Staff", "Settings", "Doctors", "Schedule", "Slots", "Patients", "Appointments"],
  endpoints: (build) => ({
    signup: build.mutation<void, { clinicName: string; email: string; password: string; phone: string }>({
      query: (body) => post("/clinics", body),
    }),
    login: build.mutation<Session, { email: string; password: string }>({
      query: (body) => post("/auth/login", body),
    }),
    refresh: build.mutation<Session, void>({ query: () => post("/auth/refresh") }),
    logout: build.mutation<void, void>({ query: () => post("/auth/logout") }),
    changePassword: build.mutation<Session, { currentPassword: string; newPassword: string }>({
      query: (body) => post("/auth/change-password", body),
    }),

    staff: build.query<Staff[], void>({ query: () => "/staff", providesTags: ["Staff"] }),
    createStaff: build.mutation<StaffPassword, { name: string; email: string; role: Role }>({
      query: (body) => post("/staff", body),
      invalidatesTags: ["Staff", "Doctors"],
    }),
    updateStaff: build.mutation<Staff, { id: string; name: string; active: boolean }>({
      query: ({ id, ...body }) => ({ url: `/staff/${id}`, method: "PATCH", body }),
      invalidatesTags: ["Staff", "Doctors", "Slots", "Appointments"],
    }),
    resetPassword: build.mutation<StaffPassword, string>({ query: (id) => post(`/staff/${id}/reset-password`) }),

    settings: build.query<ClinicSettings, void>({ query: () => "/clinic-settings", providesTags: ["Settings"] }),
    saveSettings: build.mutation<ClinicSettings, { slotDurationMinutes: number; bufferTimeMinutes: number }>({
      query: (body) => put("/clinic-settings", body),
      invalidatesTags: ["Settings", "Slots"],
    }),

    doctors: build.query<Doctor[], void>({ query: () => "/doctors", providesTags: ["Doctors"] }),
    updateDoctor: build.mutation<Doctor, { id: string; specialization: string; consultationFee: number }>({
      query: ({ id, ...body }) => put(`/doctors/${id}`, body),
      invalidatesTags: ["Doctors"],
    }),
    hours: build.query<Hours[], string>({ query: (id) => `/doctors/${id}/availability`, providesTags: ["Schedule"] }),
    saveHours: build.mutation<Hours, { doctorId: string; day: Day; hours: HoursInput }>({
      query: ({ doctorId, day, hours }) => put(`/doctors/${doctorId}/availability/${day}`, hours),
      invalidatesTags: ["Schedule", "Slots"],
    }),
    deleteHours: build.mutation<void, { doctorId: string; day: Day }>({
      query: ({ doctorId, day }) => remove(`/doctors/${doctorId}/availability/${day}`),
      invalidatesTags: ["Schedule", "Slots"],
    }),
    leaves: build.query<Leave[], string>({ query: (id) => `/doctors/${id}/leaves`, providesTags: ["Schedule"] }),
    addLeave: build.mutation<Leave, { doctorId: string; fromDate: string; toDate: string }>({
      query: ({ doctorId, ...body }) => post(`/doctors/${doctorId}/leaves`, body),
      invalidatesTags: ["Schedule", "Slots"],
    }),
    deleteLeave: build.mutation<void, { doctorId: string; id: string }>({
      query: ({ doctorId, id }) => remove(`/doctors/${doctorId}/leaves/${id}`),
      invalidatesTags: ["Schedule", "Slots"],
    }),
    slots: build.query<Slot[], { doctorId: string; date: string }>({
      query: ({ doctorId, date }) => ({ url: `/doctors/${doctorId}/slots`, params: { date } }),
      providesTags: ["Slots"],
    }),

    patients: build.query<Page<Patient>, { query: string; page: number }>({
      query: (params) => ({ url: "/patients", params }),
      providesTags: ["Patients"],
    }),
    createPatient: build.mutation<Patient, PatientDetails>({
      query: (body) => post("/patients", body),
      invalidatesTags: ["Patients"],
    }),
    updatePatient: build.mutation<Patient, PatientDetails & { id: string }>({
      query: ({ id, ...body }) => put(`/patients/${id}`, body),
      invalidatesTags: ["Patients", "Appointments"],
    }),

    appointments: build.query<Appointment[], { date: string; doctorId?: string }>({
      query: (params) => ({ url: "/appointments", params }),
      providesTags: ["Appointments"],
    }),
    // A failed booking also reloads the slots, because it usually means that someone else took one.
    book: build.mutation<Appointment, { slotId: string; patientId: string; reason: string | null }>({
      query: (body) => post("/appointments", body),
      invalidatesTags: ["Appointments", "Slots"],
    }),
    reschedule: build.mutation<Appointment, { id: string; slotId: string }>({
      query: ({ id, slotId }) => post(`/appointments/${id}/reschedule`, { slotId }),
      invalidatesTags: ["Appointments", "Slots"],
    }),
    changeAppointment: build.mutation<Appointment, { id: string; action: "check-in" | "cancel" | "no-show" }>({
      query: ({ id, action }) => post(`/appointments/${id}/${action}`),
      invalidatesTags: ["Appointments", "Slots"],
    }),
  }),
});
