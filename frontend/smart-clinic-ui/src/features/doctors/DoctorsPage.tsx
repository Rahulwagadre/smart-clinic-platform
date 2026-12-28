import { Link } from "react-router-dom";
import { api } from "../../app/api";
import { formatMoney } from "../../app/format";
import { ErrorMessage, Loading, PageTitle, Table } from "../../components/ui";

function DoctorsPage() {
  const { data: doctors, error } = api.useDoctorsQuery(undefined, {
    refetchOnMountOrArgChange: true,
    pollingInterval: 5_000,
    skipPollingIfUnfocused: true,
  });

  return (
    <>
      <PageTitle title="Doctors" />
      <ErrorMessage error={error} />
      {!doctors && !error && <Loading />}
      {doctors?.length === 0 && (
        <p>No doctors yet. <Link to="/staff" className="text-sky-800 underline">Add one under Staff</Link>.</p>
      )}
      {doctors && doctors.length > 0 && (
        <Table headings={["Name", "Specialization", "Fee", "Schedule"]}>
          {doctors.map((doctor) => (
            <tr key={doctor.id}>
              <td>{doctor.name}{!doctor.active && " (turned off)"}</td>
              <td>{doctor.specialization}</td>
              <td>{formatMoney(doctor.consultationFee)}</td>
              <td>
                <Link to={`/doctors/${doctor.id}`} className="text-sky-800 underline">
                  Set hours and leave<span className="sr-only"> for {doctor.name}</span>
                </Link>
              </td>
            </tr>
          ))}
        </Table>
      )}
    </>
  );
}

export default DoctorsPage;
