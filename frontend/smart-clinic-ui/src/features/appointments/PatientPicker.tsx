import { useDeferredValue, useState } from "react";
import { api } from "../../app/api";
import type { Patient } from "../../app/types";
import { Button, ErrorMessage, TextField } from "../../components/ui";
import PatientForm from "../patients/PatientForm";

interface Props {
  patient: Patient | null;
  onSelect: (patient: Patient | null) => void;
}

function PatientPicker({ patient, onSelect }: Props) {
  const [search, setSearch] = useState("");
  const [adding, setAdding] = useState(false);
  const query = useDeferredValue(search.trim());
  const { currentData: result, error } = api.usePatientsQuery({ query, page: 0 }, { skip: !query });

  if (patient) {
    return (
      <p className="flex flex-wrap items-center gap-3">
        <span><strong>{patient.name}</strong>, {patient.phone}</span>
        <Button variant="secondary" onClick={() => onSelect(null)}>Change patient</Button>
      </p>
    );
  }
  if (adding) {
    const save = (saved: Patient) => {
      setAdding(false);
      onSelect(saved);
    };
    return <PatientForm onSaved={save} onCancel={() => setAdding(false)} />;
  }
  return (
    <div className="space-y-3">
      <TextField label="Search by name or phone" type="search" value={search} onChange={(e) => setSearch(e.target.value)} />
      <ErrorMessage error={error} />
      {result?.total === 0 && <p>No patient matches this search.</p>}
      <ul className="space-y-1">
        {result?.items.slice(0, 5).map((item) => (
          <li key={item.id}>
            <button type="button" onClick={() => onSelect(item)}
              className="w-full rounded-md border border-slate-200 px-3 py-2 text-left hover:bg-slate-50">
              {item.name}, {item.phone}
            </button>
          </li>
        ))}
      </ul>
      {result && result.total > 5 && <p className="text-sm text-slate-600">Type more to narrow {result.total} matches.</p>}
      <Button variant="secondary" onClick={() => setAdding(true)}>Add new patient</Button>
    </div>
  );
}

export default PatientPicker;
