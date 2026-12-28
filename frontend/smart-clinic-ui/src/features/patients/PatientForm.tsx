import type { FormEvent } from "react";
import { api } from "../../app/api";
import { readError } from "../../app/readError";
import { readForm } from "../../app/readForm";
import type { Gender, Patient } from "../../app/types";
import { Button, ErrorMessage, SelectField, TextField } from "../../components/ui";

interface Props {
  /** Leave out to add a new patient. */
  patient?: Patient;
  onSaved: (patient: Patient) => void;
  onCancel: () => void;
}

function PatientForm({ patient, onSaved, onCancel }: Props) {
  const [create, creation] = api.useCreatePatientMutation();
  const [update, change] = api.useUpdatePatientMutation();
  const error = creation.error ?? change.error;
  const fieldErrors = readError(error)?.fieldErrors;

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { name, phone, dateOfBirth, gender, allergies } = readForm(e.currentTarget);
    const details = {
      name,
      phone,
      dateOfBirth: dateOfBirth || null,
      gender: (gender || null) as Gender | null,
      allergies: allergies || null,
    };
    const { data } = await (patient ? update({ id: patient.id, ...details }) : create(details));
    if (data) onSaved(data);
  };

  return (
    <form onSubmit={submit} className="grid items-start gap-4 sm:grid-cols-2">
      <h2 className="sm:col-span-2">{patient ? "Edit patient" : "New patient"}</h2>
      <TextField label="Patient name" name="name" required maxLength={255} defaultValue={patient?.name}
        error={fieldErrors?.name} />
      <TextField label="Phone" name="phone" type="tel" required maxLength={20} defaultValue={patient?.phone}
        error={fieldErrors?.phone} />
      <TextField label="Date of birth (optional)" name="dateOfBirth" type="date"
        defaultValue={patient?.dateOfBirth ?? ""} error={fieldErrors?.dateOfBirth} />
      <SelectField label="Gender (optional)" name="gender" defaultValue={patient?.gender ?? ""}>
        <option value="">Not given</option>
        <option value="FEMALE">Female</option>
        <option value="MALE">Male</option>
        <option value="OTHER">Other</option>
      </SelectField>
      <div className="sm:col-span-2">
        <TextField label="Allergies (optional)" name="allergies" maxLength={500} defaultValue={patient?.allergies ?? ""}
          error={fieldErrors?.allergies} />
      </div>
      <div className="space-y-3 sm:col-span-2">
        <ErrorMessage error={error} />
        <div className="flex gap-2">
          <Button type="submit" disabled={creation.isLoading || change.isLoading}>Save patient</Button>
          <Button variant="secondary" onClick={onCancel}>Cancel</Button>
        </div>
      </div>
    </form>
  );
}

export default PatientForm;
