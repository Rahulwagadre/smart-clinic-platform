import { Link } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate, formatMoney, STATUS_NAMES } from "../../app/format";
import type { AppointmentStatus } from "../../app/types";
import { Card, ErrorMessage, Loading, PageTitle } from "../../components/ui";

const REFRESH = { refetchOnMountOrArgChange: true };

function DashboardPage() {
  const { data: settings, error } = api.useSettingsQuery(undefined, REFRESH);
  if (error) return <ErrorMessage error={error} />;
  if (!settings) return <Loading />;
  return <Numbers today={settings.today} timezone={settings.timezone} />;
}

function Numbers({ today, timezone }: { today: string; timezone: string }) {
  const month = { month: today.slice(0, 7), timezone };
  const counts = api.useAppointmentCountsQuery(today, REFRESH);
  const patients = api.useNewPatientsQuery(month, REFRESH);
  const revenue = api.useRevenueQuery(month, REFRESH);
  const { data: doctors } = api.useDoctorsQuery();

  return (
    <>
      <PageTitle title="Dashboard"><p className="text-slate-600">{formatDate(today)}</p></PageTitle>
      <div className="space-y-5">
        <ErrorMessage error={counts.error ?? patients.error ?? revenue.error} />
        {doctors?.length === 0 && (
          <Card>
            <h2>Set up your clinic</h2>
            <p className="mt-1">
              Start by <Link to="/staff" className="text-sky-800 underline">adding a doctor</Link>, then set their
              weekly hours under Doctors.
            </p>
          </Card>
        )}
        <Card>
          <h2 className="mb-3">Appointments today</h2>
          <dl className="grid grid-cols-2 gap-4 sm:grid-cols-5">
            {(Object.keys(STATUS_NAMES) as AppointmentStatus[]).map((status) => (
              <Figure key={status} label={STATUS_NAMES[status]} value={counts.data?.[status]} />
            ))}
          </dl>
        </Card>
        <Card>
          <h2 className="mb-3">This month</h2>
          <dl className="grid grid-cols-2 gap-4 sm:grid-cols-5">
            <Figure label="New patients" value={patients.data?.newPatients} />
            <Figure label="Money received" value={revenue.data && formatMoney(revenue.data.revenue)} />
          </dl>
        </Card>
      </div>
    </>
  );
}

function Figure({ label, value }: { label: string; value?: number | string }) {
  return (
    <div>
      <dt className="text-slate-600">{label}</dt>
      <dd className="text-2xl font-semibold">{value ?? "–"}</dd>
    </div>
  );
}

export default DashboardPage;
