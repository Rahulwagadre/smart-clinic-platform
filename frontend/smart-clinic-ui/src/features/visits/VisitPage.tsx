import { Link, useParams } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate, formatTime } from "../../app/format";
import type { Patient } from "../../app/types";
import { Button, Card, ErrorMessage, Loading, PageTitle } from "../../components/ui";
import Prescription from "./Prescription";
import VisitForm from "./VisitForm";
import VisitHistory from "./VisitHistory";
import VisitNoteView from "./VisitNoteView";

function VisitPage() {
  const { id = "" } = useParams();
  const { currentData: visit, error } = api.useVisitQuery(id, { refetchOnMountOrArgChange: true });

  if (error) return <ErrorMessage error={error} />;
  if (!visit) return <Loading />;
  const completed = visit.status === "COMPLETED";
  return (
    <>
      <div className="print:hidden">
        <PageTitle title={visit.patient.name}>
          <Link to="/queue" className="text-sky-800 underline">Waiting patients</Link>
        </PageTitle>
        <div className="grid items-start gap-5 lg:grid-cols-3">
          <div className="space-y-5 lg:col-span-2">
            <Card>
              <p>{formatDate(visit.date)} at {formatTime(visit.startTime)}. Reason: {visit.reason ?? "not given"}.</p>
              <PatientFacts patient={visit.patient} />
            </Card>
            {completed ? (
              <Card className="space-y-4">
                <p role="status" className="text-green-800">Visit completed.</p>
                <VisitNoteView visit={visit} />
                {visit.prescription.length > 0 && <Button onClick={() => window.print()}>Print prescription</Button>}
              </Card>
            ) : (
              <VisitForm key={visit.id} visit={visit} />
            )}
          </div>
          <Card>
            <h2 className="mb-3">Past visits</h2>
            <VisitHistory patientId={visit.patient.id} exceptVisitId={visit.id} />
          </Card>
        </div>
      </div>
      {completed && <Prescription visit={visit} />}
    </>
  );
}

function PatientFacts({ patient }: { patient: Patient }) {
  return (
    <>
      <p>
        {patient.dateOfBirth ? `Born ${formatDate(patient.dateOfBirth)}` : "Date of birth not given"}
        {patient.gender && `, ${patient.gender.toLowerCase()}`}
      </p>
      {patient.allergies
        ? <p className="mt-2 rounded-md bg-red-50 px-3 py-2 font-semibold text-red-800">Allergies: {patient.allergies}</p>
        : <p>No allergies recorded</p>}
    </>
  );
}

export default VisitPage;
