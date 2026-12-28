import { useDeferredValue, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate } from "../../app/format";
import { useAppSelector } from "../../app/store";
import type { Patient } from "../../app/types";
import { Button, Card, ErrorMessage, Loading, PageTitle, Pager, Table, TextField } from "../../components/ui";
import PatientForm from "./PatientForm";

function PatientsPage() {
  const isDoctor = useAppSelector((state) => state.session.user?.role === "DOCTOR");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Patient | "new" | null>(null);
  const { data, error } = api.usePatientsQuery({ query: useDeferredValue(search), page });

  return (
    <>
      <PageTitle title="Patients">
        {!isDoctor && <Button onClick={() => setEditing("new")}>Add patient</Button>}
      </PageTitle>
      <div className="space-y-5">
        {editing && (
          <Card>
            <PatientForm key={editing === "new" ? "new" : editing.id} patient={editing === "new" ? undefined : editing}
              onSaved={() => setEditing(null)} onCancel={() => setEditing(null)} />
          </Card>
        )}
        <div className="max-w-sm">
          <TextField label="Search by name or phone" type="search" value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }} />
        </div>
        <ErrorMessage error={error} />
        {!data && !error && <Loading />}
        {data?.total === 0 && <p>{search ? "No patient matches this search." : "No patients yet."}</p>}
        {data && data.total > 0 && (
          <>
            <Table headings={["Name", "Phone", "Date of birth", "Allergies", "Actions"]}>
              {data.items.map((patient) => (
                <tr key={patient.id}>
                  <td>{patient.name}</td>
                  <td>{patient.phone}</td>
                  <td>{patient.dateOfBirth ? formatDate(patient.dateOfBirth) : "–"}</td>
                  <td>{patient.allergies ?? "–"}</td>
                  <td>
                    {isDoctor ? (
                      <Link to={`/patients/${patient.id}`} className="text-sky-800 underline">
                        Past visits<span className="sr-only"> of {patient.name}</span>
                      </Link>
                    ) : (
                      <Button variant="secondary" aria-label={`Edit ${patient.name}`} onClick={() => setEditing(patient)}>
                        Edit
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </Table>
            <Pager result={data} onChange={setPage} />
          </>
        )}
      </div>
    </>
  );
}

export default PatientsPage;
