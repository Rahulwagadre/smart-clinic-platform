import { formatDate } from "../../app/format";
import { useAppSelector } from "../../app/store";
import type { Visit } from "../../app/types";
import MedicineList from "./MedicineList";

/** Appears only on paper. */
function Prescription({ visit }: { visit: Visit }) {
  const clinicName = useAppSelector((state) => state.session.user?.clinicName);
  const { patient } = visit;
  return (
    <article className="hidden space-y-4 print:block">
      <header className="border-b border-slate-400 pb-3">
        <h1>{clinicName}</h1>
        <p>{visit.doctorName}</p>
      </header>
      <p>
        <strong>{patient.name}</strong>, {patient.phone}
        {patient.dateOfBirth && `, born ${formatDate(patient.dateOfBirth)}`}
        <br />Date: {formatDate(visit.date)}
        <br />Diagnosis: {visit.diagnosis}
        {patient.allergies && <><br />Allergies: {patient.allergies}</>}
      </p>
      <h2>Prescription</h2>
      <MedicineList items={visit.prescription} />
      <p className="pt-16 text-right">Signature: ______________________</p>
    </article>
  );
}

export default Prescription;
