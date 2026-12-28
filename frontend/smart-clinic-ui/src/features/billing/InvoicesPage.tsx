import { useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate, formatMoney } from "../../app/format";
import type { InvoiceStatus } from "../../app/types";
import { ErrorMessage, Loading, PageTitle, Pager, SelectField, Table } from "../../components/ui";

function InvoicesPage() {
  const [status, setStatus] = useState<InvoiceStatus | "">("");
  const [page, setPage] = useState(0);
  const { data, error } = api.useInvoicesQuery(
    { status: status || undefined, page },
    { refetchOnMountOrArgChange: true, pollingInterval: 30_000, skipPollingIfUnfocused: true },
  );

  return (
    <>
      <PageTitle title="Invoices">
        <SelectField label="Show" value={status}
          onChange={(e) => {
            setStatus(e.target.value as InvoiceStatus | "");
            setPage(0);
          }}>
          <option value="">All invoices</option>
          <option value="DRAFT">To be paid</option>
          <option value="PAID">Paid</option>
        </SelectField>
      </PageTitle>
      <div className="space-y-5">
        <ErrorMessage error={error} />
        {!data && !error && <Loading />}
        {data?.total === 0 && <p>No invoices here. One appears by itself when a doctor completes a visit.</p>}
        {data && data.total > 0 && (
          <>
            <Table headings={["Invoice", "Date", "Patient", "Doctor", "Total", "Status"]}>
              {data.items.map((invoice) => (
                <tr key={invoice.id}>
                  <td><Link to={`/invoices/${invoice.id}`} className="text-sky-800 underline">No. {invoice.number}</Link></td>
                  <td>{formatDate(invoice.visitDate)}</td>
                  <td>{invoice.patientName}</td>
                  <td>{invoice.doctorName}</td>
                  <td>{formatMoney(invoice.total)}</td>
                  <td>{invoice.status === "PAID" ? "Paid" : "To be paid"}</td>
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

export default InvoicesPage;
