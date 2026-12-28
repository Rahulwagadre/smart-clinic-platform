import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { readError } from "../api/apiClient";
import { getDoctors } from "../api/doctorApi";
import { clearSession, getUser } from "../auth/session";

function DashboardPage() {
  const navigate = useNavigate();
  const user = getUser();
  const [doctors, setDoctors] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    getDoctors()
      .then((response) => setDoctors(response.data))
      .catch((err) => setError(readError(err).message));
  }, []);

  const handleLogout = () => {
    clearSession();
    navigate("/", { replace: true });
  };

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>{user.clinicName}</h1>
          <p className="muted">{user.email}</p>
        </div>
        <button type="button" className="secondary" onClick={handleLogout}>Log out</button>
      </header>

      <section aria-labelledby="doctors-heading">
        <h2 id="doctors-heading">Doctors</h2>
        {error && <p className="error" role="alert">{error}</p>}
        {!error && !doctors && <p className="muted">Loading…</p>}
        {doctors?.length === 0 && <p className="muted">No doctors have been added yet.</p>}
        {doctors?.length > 0 && (
          <ul>
            {doctors.map((doctor) => <li key={doctor.id}>{doctor.name}, {doctor.specialization}</li>)}
          </ul>
        )}
      </section>
    </main>
  );
}

export default DashboardPage;
