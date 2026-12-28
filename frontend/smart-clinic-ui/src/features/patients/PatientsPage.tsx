import { useDeferredValue, useState } from "react";
import { api } from "../../app/api";
import { formatDate } from "../../app/format";
import type { Patient } from "../../app/types";
import { Button, Card, ErrorMessage, Loading, PageTitle, Table, TextField } from "../../components/ui";
import PatientForm from "./PatientForm";

function PatientsPage() {
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Patient | "new" | null>(null);
  const { data, error } = api.usePatientsQuery({ query: useDeferredValue(search), page });
  const lastPage = data ? Math.max(0, Math.ceil(data.total / data.size) - 1) : 0;

  return (
    <>
      <PageTitle title="Patients">
        <Button onClick={() => setEditing("new")}>Add patient</Button>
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
                    <Button variant="secondary" aria-label={`Edit ${patient.name}`} onClick={() => setEditing(patient)}>
                      Edit
                    </Button>
                  </td>
                </tr>
              ))}
            </Table>
            {lastPage > 0 && (
              <nav aria-label="Pages" className="flex items-center gap-3">
                <Button variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
                Page {page + 1} of {lastPage + 1}
                <Button variant="secondary" disabled={page >= lastPage} onClick={() => setPage(page + 1)}>Next</Button>
              </nav>
            )}
          </>
        )}
      </div>
    </>
  );
}

export default PatientsPage;
