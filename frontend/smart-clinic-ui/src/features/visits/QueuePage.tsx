import { Link } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate, formatTime } from "../../app/format";
import { ErrorMessage, Loading, PageTitle, Table } from "../../components/ui";

function QueuePage() {
  const { data: queue, error } = api.useQueueQuery(undefined, {
    refetchOnMountOrArgChange: true,
    pollingInterval: 15_000,
    skipPollingIfUnfocused: true,
  });

  return (
    <>
      <PageTitle title="Waiting patients" />
      <ErrorMessage error={error} />
      {!queue && !error && <Loading />}
      {queue?.length === 0 && <p>Nobody is waiting. Patients appear here when the front desk checks them in.</p>}
      {queue && queue.length > 0 && (
        <Table headings={["Time", "Patient", "Reason", "Visit"]}>
          {queue.map((item) => (
            <tr key={item.visitId}>
              <td>{formatTime(item.startTime)}<br /><span className="text-sm text-slate-600">{formatDate(item.date)}</span></td>
              <td>{item.patientName}</td>
              <td>{item.reason ?? "–"}</td>
              <td>
                <Link to={`/visits/${item.visitId}`} className="rounded-md bg-sky-700 px-3 py-1.5 font-medium text-white hover:bg-sky-800">
                  Open<span className="sr-only"> visit of {item.patientName}</span>
                </Link>
              </td>
            </tr>
          ))}
        </Table>
      )}
    </>
  );
}

export default QueuePage;
