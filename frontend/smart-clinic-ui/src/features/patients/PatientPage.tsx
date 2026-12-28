import { Link, useParams } from "react-router-dom";
import { api } from "../../app/api";
import { Card, ErrorMessage, Loading, PageTitle } from "../../components/ui";
import VisitHistory from "../visits/VisitHistory";

function PatientPage() {
  const { id = "" } = useParams();
  const { currentData: patient, error } = api.usePatientQuery(id);

  if (error) return <ErrorMessage error={error} />;
  if (!patient) return <Loading />;
  return (
    <>
      <PageTitle title={patient.name}>
        <Link to="/patients" className="text-sky-800 underline">All patients</Link>
      </PageTitle>
      <Card className="max-w-2xl space-y-3">
        <p>Phone: {patient.phone}. Allergies: {patient.allergies ?? "none recorded"}.</p>
        <h2>Past visits</h2>
        <VisitHistory patientId={patient.id} />
      </Card>
    </>
  );
}

export default PatientPage;
