import { Link } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate } from "../../app/format";
import { ErrorMessage, Loading } from "../../components/ui";
import VisitNoteView from "./VisitNoteView";

function VisitHistory({ patientId, exceptVisitId }: { patientId: string; exceptVisitId?: string }) {
  const { currentData, error } = api.useHistoryQuery(patientId, { refetchOnMountOrArgChange: true });
  const visits = currentData?.filter((visit) => visit.id !== exceptVisitId);

  if (error) return <ErrorMessage error={error} />;
  if (!visits) return <Loading />;
  if (visits.length === 0) return <p className="text-slate-600">No earlier visits.</p>;
  return (
    <ul className="space-y-3">
      {visits.map((visit) => (
        <li key={visit.id}>
          <details>
            <summary className="cursor-pointer">{formatDate(visit.date)}: {visit.diagnosis}</summary>
            <div className="mt-2 space-y-2 border-l-2 border-slate-200 pl-3">
              <p>{visit.doctorName}</p>
              <VisitNoteView visit={visit} />
              <Link to={`/visits/${visit.id}`} className="text-sky-800 underline">Open to print</Link>
            </div>
          </details>
        </li>
      ))}
    </ul>
  );
}

export default VisitHistory;
