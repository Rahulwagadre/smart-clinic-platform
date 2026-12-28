import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../../app/api";
import type { Patient } from "../../app/types";
import { Button, Card, ErrorMessage, PageTitle, TextField } from "../../components/ui";
import PatientPicker from "./PatientPicker";
import SlotPicker from "./SlotPicker";

function BookingPage() {
  const navigate = useNavigate();
  const [patient, setPatient] = useState<Patient | null>(null);
  const [slotId, setSlotId] = useState<string | null>(null);
  const [reason, setReason] = useState("");
  const [book, { isLoading, error }] = api.useBookMutation();

  const save = async () => {
    if (!patient || !slotId) return;
    const { data } = await book({ slotId, patientId: patient.id, reason: reason.trim() || null });
    if (data) navigate(`/appointments?date=${data.date}`);
    else setSlotId(null);
  };

  return (
    <>
      <PageTitle title="Book an appointment" />
      <div className="max-w-2xl space-y-5">
        <Card className="space-y-3">
          <h2>Patient</h2>
          <PatientPicker patient={patient} onSelect={setPatient} />
        </Card>
        <Card className="space-y-3">
          <h2>Doctor and time</h2>
          <SlotPicker selected={slotId} onSelect={setSlotId} />
        </Card>
        <Card className="space-y-4">
          <TextField label="Reason for the visit (optional)" maxLength={500} value={reason}
            onChange={(e) => setReason(e.target.value)} />
          <ErrorMessage error={error} />
          <div className="flex gap-2">
            <Button disabled={!patient || !slotId || isLoading} onClick={save}>Book appointment</Button>
            <Button variant="secondary" onClick={() => navigate("/appointments")}>Cancel</Button>
          </div>
        </Card>
      </div>
    </>
  );
}

export default BookingPage;
