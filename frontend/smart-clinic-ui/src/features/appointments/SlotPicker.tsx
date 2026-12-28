import { useState } from "react";
import { api } from "../../app/api";
import { formatTime } from "../../app/format";
import { ErrorMessage, Loading, SelectField, TextField } from "../../components/ui";

interface Props {
  initialDoctorId?: string;
  selected: string | null;
  onSelect: (slotId: string | null) => void;
}

/** Choose a doctor and a day, then one of the free times. */
function SlotPicker({ initialDoctorId = "", selected, onSelect }: Props) {
  const { data: doctors, error: doctorsError } = api.useDoctorsQuery();
  const { data: settings, error: settingsError } = api.useSettingsQuery();
  const [doctorId, setDoctorId] = useState(initialDoctorId);
  const [chosenDate, setChosenDate] = useState<string | null>(null);
  const date = chosenDate ?? settings?.today ?? "";

  // Other people book too, so always ask the server again.
  const slots = api.useSlotsQuery({ doctorId, date }, { skip: !doctorId || !date, refetchOnMountOrArgChange: true });

  return (
    <div className="space-y-4">
      <ErrorMessage error={doctorsError ?? settingsError} />
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField label="Doctor" value={doctorId}
          onChange={(e) => {
            setDoctorId(e.target.value);
            onSelect(null);
          }}>
          <option value="">Choose a doctor</option>
          {doctors?.filter((doctor) => doctor.active).map((doctor) => (
            <option key={doctor.id} value={doctor.id}>{doctor.name} ({doctor.specialization})</option>
          ))}
        </SelectField>
        <TextField label="Date" type="date" value={date} min={settings?.today} max={settings?.lastBookingDate}
          onChange={(e) => {
            setChosenDate(e.target.value);
            onSelect(null);
          }} />
      </div>
      {doctorId && date && (
        <fieldset>
          <legend className="mb-1 font-medium">Time</legend>
          <ErrorMessage error={slots.error} />
          {slots.isFetching && !slots.currentData && <Loading />}
          {slots.currentData?.length === 0 && <p>The doctor does not work on this day.</p>}
          <div className="flex flex-wrap gap-2">
            {slots.currentData?.map((slot) => (
              <button key={slot.id} type="button" disabled={!slot.available} aria-pressed={slot.id === selected}
                onClick={() => onSelect(slot.id)}
                className="rounded-md border border-slate-400 bg-white px-3 py-2 hover:bg-slate-50 disabled:cursor-not-allowed disabled:border-slate-200 disabled:bg-slate-100 disabled:text-slate-500 disabled:line-through aria-pressed:border-sky-700 aria-pressed:bg-sky-700 aria-pressed:text-white">
                {formatTime(slot.startTime)}
              </button>
            ))}
          </div>
        </fieldset>
      )}
    </div>
  );
}

export default SlotPicker;
