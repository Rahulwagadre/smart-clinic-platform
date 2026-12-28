import type { FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { api } from "../../app/api";
import { formatDate, formatMoney, PAYMENT_NAMES } from "../../app/format";
import { readError } from "../../app/readError";
import { readForm } from "../../app/readForm";
import { useAppSelector } from "../../app/store";
import type { Invoice, PaymentMethod } from "../../app/types";
import { Button, Card, ErrorMessage, Loading, PageTitle, SelectField, TextField } from "../../components/ui";

function InvoicePage() {
  const { id = "" } = useParams();
  const clinicName = useAppSelector((state) => state.session.user?.clinicName);
  const { currentData: invoice, error } = api.useInvoiceQuery(id, { refetchOnMountOrArgChange: true });
  const [removeItem, removal] = api.useRemoveInvoiceItemMutation();

  if (error) return <ErrorMessage error={error} />;
  if (!invoice) return <Loading />;
  const isDraft = invoice.status === "DRAFT";
  return (
    <>
      <div className="print:hidden">
        <PageTitle title={`Invoice ${invoice.number}`}>
          <Link to="/invoices" className="text-sky-800 underline">All invoices</Link>
        </PageTitle>
      </div>
      <div className="grid items-start gap-5 lg:grid-cols-3 print:block">
        <Card className="space-y-4 lg:col-span-2 print:border-0 print:p-0">
          <header className="hidden border-b border-slate-400 pb-3 print:block">
            <h1>{clinicName}</h1>
            <p>Invoice {invoice.number}</p>
          </header>
          <p>
            <strong>{invoice.patientName}</strong>, {invoice.patientPhone}
            <br />Visit on {formatDate(invoice.visitDate)} with {invoice.doctorName}
          </p>
          <table className="w-full">
            <thead className="text-left text-sm text-slate-600">
              <tr><th className="py-1 font-medium">Description</th><th className="text-right font-medium">Amount</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-200 border-y border-slate-200">
              {invoice.items.map((item, index) => (
                <tr key={item.id}>
                  <td className="py-2">
                    {item.description}
                    {isDraft && index > 0 && (
                      <Button variant="secondary" className="ml-3 text-sm print:hidden"
                        aria-label={`Remove ${item.description}`}
                        onClick={() => removeItem({ id: invoice.id, itemId: item.id })}>
                        Remove
                      </Button>
                    )}
                  </td>
                  <td className="text-right">{formatMoney(item.amount)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr className="text-lg font-semibold">
                <th scope="row" className="py-2 text-left">Total</th>
                <td className="text-right">{formatMoney(invoice.total)}</td>
              </tr>
            </tfoot>
          </table>
          <ErrorMessage error={removal.error} />
          {invoice.paidAt && invoice.paymentMethod
            ? <p role="status">Paid by {PAYMENT_NAMES[invoice.paymentMethod]} on {new Date(invoice.paidAt).toLocaleDateString("en-IN", { dateStyle: "medium" })}.</p>
            : <p className="hidden print:block">Not paid yet.</p>}
          <Button variant="secondary" className="print:hidden" onClick={() => window.print()}>Print invoice</Button>
        </Card>
        {isDraft && (
          <div className="space-y-5 print:hidden">
            <PaymentCard invoice={invoice} />
            <AddItemCard invoiceId={invoice.id} />
          </div>
        )}
      </div>
    </>
  );
}

function PaymentCard({ invoice }: { invoice: Invoice }) {
  const [pay, { isLoading, error }] = api.usePayMutation();

  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { method } = readForm(e.currentTarget);
    pay({ id: invoice.id, method: method as PaymentMethod, amount: invoice.total });
  };

  return (
    <Card>
      <form onSubmit={submit} className="space-y-4">
        <h2>Record payment</h2>
        <SelectField label="Paid by" name="method">
          {Object.entries(PAYMENT_NAMES).map(([value, name]) => <option key={value} value={value}>{name}</option>)}
        </SelectField>
        <ErrorMessage error={error} />
        <Button type="submit" disabled={isLoading}>Mark {formatMoney(invoice.total)} as paid</Button>
      </form>
    </Card>
  );
}

function AddItemCard({ invoiceId }: { invoiceId: string }) {
  const [addItem, { isLoading, error }] = api.useAddInvoiceItemMutation();
  const fieldErrors = readError(error)?.fieldErrors;

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = e.currentTarget;
    const { description, amount } = readForm(form);
    const { data } = await addItem({ id: invoiceId, description, amount: Number(amount) });
    if (data) form.reset();
  };

  return (
    <Card>
      <form onSubmit={submit} className="space-y-4">
        <h2>Add a charge</h2>
        <TextField label="Description" name="description" required maxLength={255} error={fieldErrors?.description} />
        <TextField label="Amount (₹)" name="amount" type="number" min={0.01} max={9999999.99} step={0.01} required
          error={fieldErrors?.amount} />
        <ErrorMessage error={error} />
        <Button type="submit" variant="secondary" disabled={isLoading}>Add charge</Button>
      </form>
    </Card>
  );
}

export default InvoicePage;
