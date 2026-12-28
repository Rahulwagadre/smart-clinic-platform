import type { FormEvent } from "react";
import { api } from "../../app/api";
import { formatTime } from "../../app/format";
import { readForm } from "../../app/readForm";
import { DAYS, type Day, type Hours } from "../../app/types";
import { Button, Card, ErrorMessage, Loading } from "../../components/ui";

function WeeklyHoursCard({ doctorId }: { doctorId: string }) {
  const { data: hours, error } = api.useHoursQuery(doctorId);
  return (
    <Card>
      <h2>Weekly hours</h2>
      <p className="mb-3 text-sm text-slate-600">
        Leave the break empty if there is none. New hours change free times only. Booked appointments stay.
      </p>
      <ErrorMessage error={error} />
      {!hours && !error && <Loading />}
      <div className="divide-y divide-slate-200">
        {hours && DAYS.map((day) => (
          <DayRow key={day} doctorId={doctorId} day={day} saved={hours.find((item) => item.dayOfWeek === day)} />
        ))}
      </div>
    </Card>
  );
}

function DayRow({ doctorId, day, saved }: { doctorId: string; day: Day; saved?: Hours }) {
  const [save, saving] = api.useSaveHoursMutation();
  const [remove, removal] = api.useDeleteHoursMutation();
  const dayName = day[0] + day.slice(1).toLowerCase();

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { startTime, endTime, breakStart, breakEnd } = readForm(e.currentTarget);
    await save({
      doctorId,
      day,
      hours: { startTime, endTime, breakStart: breakStart || null, breakEnd: breakEnd || null },
    });
  };

  const time = (label: string, name: "startTime" | "endTime" | "breakStart" | "breakEnd", required = false) => (
    <label className="text-sm">
      {label}
      <input type="time" name={name} required={required} aria-label={`${dayName} ${label.toLowerCase()}`}
        defaultValue={saved?.[name] ? formatTime(saved[name]) : ""}
        className="ml-2 rounded-md border border-slate-400 px-2 py-1" />
    </label>
  );

  // The key resets the inputs when the saved hours are removed.
  return (
    <form key={saved ? "working" : "off"} onSubmit={submit} className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3">
      <span className="w-40 font-medium">
        {dayName}{!saved && <span className="font-normal text-slate-600"> (day off)</span>}
      </span>
      {time("From", "startTime", true)}
      {time("To", "endTime", true)}
      {time("Break from", "breakStart")}
      {time("Break to", "breakEnd")}
      <Button type="submit" disabled={saving.isLoading} aria-label={`Save ${dayName}`}>Save</Button>
      {saved && (
        <Button variant="secondary" disabled={removal.isLoading} aria-label={`Make ${dayName} a day off`}
          onClick={() => remove({ doctorId, day })}>
          Day off
        </Button>
      )}
      {saving.isSuccess && saved && <span role="status" className="text-green-800">Saved</span>}
      <ErrorMessage error={saving.error ?? removal.error} />
    </form>
  );
}

export default WeeklyHoursCard;
