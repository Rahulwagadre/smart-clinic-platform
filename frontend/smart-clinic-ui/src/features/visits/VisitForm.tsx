import { useRef, useState, type FormEvent } from "react";
import { api } from "../../app/api";
import { readError } from "../../app/readError";
import { readForm } from "../../app/readForm";
import type { PrescriptionItem, Visit, VisitNote } from "../../app/types";
import { Button, Card, ErrorMessage, Success, TextArea, TextField } from "../../components/ui";

const PRESCRIPTION_FIELDS = [
  { name: "medicine", width: "sm:col-span-4", label: "Medicine", maxLength: 255, required: true },
  { name: "dose", width: "sm:col-span-2", label: "Dose", maxLength: 100, placeholder: "1 tablet" },
  { name: "frequency", width: "sm:col-span-2", label: "How often", maxLength: 100, placeholder: "Twice a day" },
  { name: "days", width: "", label: "Days", type: "number", min: 1, max: 365 },
  { name: "instructions", width: "sm:col-span-2", label: "Instructions", maxLength: 255, placeholder: "After food" },
] as const;

/** Row keys keep typed text with its row when another row is removed. */
interface Row {
  key: number;
  item?: PrescriptionItem;
}

function VisitForm({ visit }: { visit: Visit }) {
  const form = useRef<HTMLFormElement>(null);
  const [rows, setRows] = useState<Row[]>(() => visit.prescription.map((item, key) => ({ key, item })));
  const nextKey = useRef(rows.length);
  const [save, saving] = api.useSaveVisitMutation();
  const [complete, completion] = api.useCompleteVisitMutation();
  const fieldErrors = readError(saving.error)?.fieldErrors;
  const busy = saving.isLoading || completion.isLoading;

  const readNote = (): VisitNote => {
    const values = readForm(form.current!);
    const text = (name: string) => values[name].trim() || null;
    const number = (name: string) => (values[name] ? Number(values[name]) : null);
    return {
      temperatureF: number("temperatureF"),
      bloodPressure: text("bloodPressure"),
      pulse: number("pulse"),
      weightKg: number("weightKg"),
      notes: text("notes"),
      diagnosis: text("diagnosis"),
      prescription: rows.map(({ key }) => ({
        medicine: values[`medicine-${key}`],
        dose: text(`dose-${key}`),
        frequency: text(`frequency-${key}`),
        days: number(`days-${key}`),
        instructions: text(`instructions-${key}`),
      })),
    };
  };

  /** "Saved" must not stay on screen next to unsaved changes. */
  const changed = () => {
    if (saving.isSuccess) saving.reset();
  };

  const changeRows = (newRows: Row[]) => {
    setRows(newRows);
    changed();
  };

  const saveNote = (e: FormEvent) => {
    e.preventDefault();
    completion.reset();
    save({ id: visit.id, note: readNote() });
  };

  const saveAndComplete = async () => {
    if (!form.current!.reportValidity()) return;
    const { data } = await save({ id: visit.id, note: readNote() });
    if (!data) return;
    if (!window.confirm("Complete this visit? The note and prescription can't be changed afterwards.")) return;
    complete(visit.id);
  };

  return (
    <form ref={form} onSubmit={saveNote} onChange={changed} className="space-y-5">
      <Card className="grid items-start gap-4 sm:grid-cols-4">
        <h2 className="sm:col-span-4">Vitals</h2>
        <TextField label="Temperature (°F)" name="temperatureF" type="number" min={80} max={115} step={0.1}
          defaultValue={visit.temperatureF ?? ""} error={fieldErrors?.temperatureF} />
        <TextField label="Blood pressure" name="bloodPressure" placeholder="120/80" pattern="[0-9]{2,3}/[0-9]{2,3}"
          title="Like 120/80" defaultValue={visit.bloodPressure ?? ""} error={fieldErrors?.bloodPressure} />
        <TextField label="Pulse" name="pulse" type="number" min={20} max={300}
          defaultValue={visit.pulse ?? ""} error={fieldErrors?.pulse} />
        <TextField label="Weight (kg)" name="weightKg" type="number" min={0.3} max={500} step={0.1}
          defaultValue={visit.weightKg ?? ""} error={fieldErrors?.weightKg} />
      </Card>

      <Card className="space-y-4">
        <h2>Note</h2>
        <TextArea label="Findings" name="notes" rows={4} maxLength={5000} defaultValue={visit.notes ?? ""}
          error={fieldErrors?.notes} />
        <TextField label="Diagnosis" name="diagnosis" maxLength={1000} defaultValue={visit.diagnosis ?? ""}
          error={fieldErrors?.diagnosis} />
      </Card>

      <Card className="space-y-4">
        <h2>Prescription</h2>
        {rows.length === 0 && <p className="text-slate-600">No medicines.</p>}
        {rows.map(({ key, item }, index) => (
          <fieldset key={key} className="grid items-end gap-3 border-b border-slate-200 pb-4 sm:grid-cols-6">
            <legend className="mb-1 text-sm text-slate-600">Medicine {index + 1}</legend>
            {PRESCRIPTION_FIELDS.map(({ name, width, ...field }) => (
              <div key={name} className={width}>
                <TextField name={`${name}-${key}`} defaultValue={item?.[name] ?? ""} {...field} />
              </div>
            ))}
            <Button variant="secondary" aria-label={`Remove medicine ${index + 1}`}
              onClick={() => changeRows(rows.filter((row) => row.key !== key))}>
              Remove
            </Button>
          </fieldset>
        ))}
        <Button variant="secondary" disabled={rows.length >= 50}
          onClick={() => changeRows([...rows, { key: nextKey.current++ }])}>
          Add medicine
        </Button>
      </Card>

      <ErrorMessage error={saving.error ?? completion.error} />
      {saving.isSuccess && !completion.error && <Success>Saved.</Success>}
      <div className="flex gap-2">
        <Button disabled={busy} onClick={saveAndComplete}>Complete visit</Button>
        <Button type="submit" variant="secondary" disabled={busy}>Save for now</Button>
      </div>
    </form>
  );
}

export default VisitForm;
