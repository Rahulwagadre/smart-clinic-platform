import type { Visit } from "../../app/types";
import MedicineList from "./MedicineList";

/** A finished note, for reading only. */
function VisitNoteView({ visit }: { visit: Visit }) {
  const vitals = [
    visit.temperatureF && `${visit.temperatureF} °F`,
    visit.bloodPressure && `BP ${visit.bloodPressure}`,
    visit.pulse && `pulse ${visit.pulse}`,
    visit.weightKg && `${visit.weightKg} kg`,
  ].filter(Boolean);

  return (
    <div className="space-y-2">
      <p><strong>Diagnosis:</strong> {visit.diagnosis}</p>
      {vitals.length > 0 && <p><strong>Vitals:</strong> {vitals.join(", ")}</p>}
      {visit.notes && <p className="whitespace-pre-wrap"><strong>Findings:</strong> {visit.notes}</p>}
      {visit.prescription.length > 0 && (
        <>
          <p><strong>Prescription:</strong></p>
          <MedicineList items={visit.prescription} />
        </>
      )}
    </div>
  );
}

export default VisitNoteView;
