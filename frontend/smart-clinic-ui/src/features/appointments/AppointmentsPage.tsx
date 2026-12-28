import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate, formatTime, STATUS_NAMES } from "../../app/format";
import { useAppSelector } from "../../app/store";
import type { Appointment, AppointmentStatus } from "../../app/types";
import { Button, Card, ErrorMessage, Loading, PageTitle, SelectField, Table, TextField } from "../../components/ui";
import SlotPicker from "./SlotPicker";

const STATUS_COLORS: Record<AppointmentStatus, string> = {
  BOOKED: "bg-sky-100 text-sky-900",
  CHECKED_IN: "bg-green-100 text-green-900",
  COMPLETED: "bg-slate-200 text-slate-800",
  CANCELLED: "bg-slate-100 text-slate-600",
  NO_SHOW: "bg-amber-100 text-amber-900",
};

function AppointmentsPage() {
  const isDoctor = useAppSelector((state) => state.session.user?.role === "DOCTOR");
  const { data: settings, error: settingsError } = api.useSettingsQuery();
  const { data: doctors } = api.useDoctorsQuery(undefined, { skip: isDoctor });
  const [params, setParams] = useSearchParams();
  const [moving, setMoving] = useState<Appointment | null>(null);
  const date = params.get("date") || settings?.today || "";
  const doctorId = params.get("doctor") || undefined;

  const { currentData: appointments, error } = api.useAppointmentsQuery(
    { date, doctorId },
    { skip: !date, refetchOnMountOrArgChange: true, pollingInterval: 30_000, skipPollingIfUnfocused: true },
  );

  const setFilter = (name: string, value: string) => {
    setParams((current) => {
      if (value) current.set(name, value);
      else current.delete(name);
      return current;
    });
    setMoving(null);
  };

  return (
    <>
      <PageTitle title={isDoctor ? "My appointments" : "Appointments"}>
        {!isDoctor && (
          <Link to="/appointments/new" className="rounded-md bg-sky-700 px-3 py-1.5 font-medium text-white hover:bg-sky-800">
            Book appointment
          </Link>
        )}
      </PageTitle>
      <div className="space-y-5">
        <div className="flex flex-wrap items-end gap-4">
          <TextField label="Date" type="date" value={date} onChange={(e) => setFilter("date", e.target.value)} />
          {!isDoctor && (
            <SelectField label="Doctor" value={doctorId ?? ""} onChange={(e) => setFilter("doctor", e.target.value)}>
              <option value="">All doctors</option>
              {doctors?.map((doctor) => <option key={doctor.id} value={doctor.id}>{doctor.name}</option>)}
            </SelectField>
          )}
          {settings && date !== settings.today && (
            <Button variant="secondary" onClick={() => setFilter("date", "")}>Back to today</Button>
          )}
        </div>

        {moving && <MoveCard key={moving.id} appointment={moving} onClose={() => setMoving(null)} />}

        <ErrorMessage error={settingsError ?? error} />
        {!appointments && !error && !settingsError && <Loading />}
        {appointments?.length === 0 && <p>No appointments on {formatDate(date)}.</p>}
        {appointments && appointments.length > 0 && (
          <Table headings={["Time", "Patient", ...(isDoctor ? [] : ["Doctor"]), "Reason", "Status", ...(isDoctor ? [] : ["Actions"])]}>
            {appointments.map((appointment) => (
              <tr key={appointment.id}>
                <td className="whitespace-nowrap">{formatTime(appointment.startTime)}–{formatTime(appointment.endTime)}</td>
                <td>{appointment.patientName}<br /><span className="text-sm text-slate-600">{appointment.patientPhone}</span></td>
                {!isDoctor && <td>{appointment.doctorName}</td>}
                <td>{appointment.reason ?? "–"}</td>
                <td>
                  <span className={`rounded-full px-2 py-1 text-sm whitespace-nowrap ${STATUS_COLORS[appointment.status]}`}>
                    {STATUS_NAMES[appointment.status]}
                  </span>
                </td>
                {!isDoctor && (
                  <td><Actions appointment={appointment} today={settings?.today ?? ""} onMove={() => setMoving(appointment)} /></td>
                )}
              </tr>
            ))}
          </Table>
        )}
      </div>
    </>
  );
}

function Actions({ appointment, today, onMove }: { appointment: Appointment; today: string; onMove: () => void }) {
  const [change, { isLoading, error }] = api.useChangeAppointmentMutation();
  if (appointment.status !== "BOOKED") return null;

  const { id, date, patientName } = appointment;
  const confirmAnd = (question: string, action: "cancel" | "no-show") => {
    if (window.confirm(question)) change({ id, action });
  };
  return (
    <div className="space-y-2">
      <div className="flex flex-wrap gap-2">
        {date === today && <Button disabled={isLoading} onClick={() => change({ id, action: "check-in" })}>Check in</Button>}
        <Button variant="secondary" disabled={isLoading} onClick={onMove}>Move</Button>
        {date <= today && (
          <Button variant="secondary" disabled={isLoading}
            onClick={() => confirmAnd(`Mark ${patientName} as a no-show?`, "no-show")}>
            No-show
          </Button>
        )}
        <Button variant="secondary" disabled={isLoading}
          onClick={() => confirmAnd(`Cancel the appointment of ${patientName}?`, "cancel")}>
          Cancel
        </Button>
      </div>
      <ErrorMessage error={error} />
    </div>
  );
}

function MoveCard({ appointment, onClose }: { appointment: Appointment; onClose: () => void }) {
  const [slotId, setSlotId] = useState<string | null>(null);
  const [reschedule, { data: moved, isLoading, error }] = api.useRescheduleMutation();

  const save = async () => {
    if (!slotId) return;
    await reschedule({ id: appointment.id, slotId });
    setSlotId(null);
  };

  return (
    <Card className="max-w-2xl space-y-4">
      <h2>Move the appointment of {appointment.patientName}</h2>
      {moved ? (
        <>
          <p role="status">Moved to {formatDate(moved.date)} at {formatTime(moved.startTime)} with {moved.doctorName}.</p>
          <Button variant="secondary" onClick={onClose}>Close</Button>
        </>
      ) : (
        <>
          <SlotPicker initialDoctorId={appointment.doctorId} selected={slotId} onSelect={setSlotId} />
          <ErrorMessage error={error} />
          <div className="flex gap-2">
            <Button disabled={!slotId || isLoading} onClick={save}>Move appointment</Button>
            <Button variant="secondary" onClick={onClose}>Keep as it is</Button>
          </div>
        </>
      )}
    </Card>
  );
}

export default AppointmentsPage;
