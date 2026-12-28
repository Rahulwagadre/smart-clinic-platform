import type { FormEvent } from "react";
import { api } from "../../app/api";
import { formatDate } from "../../app/format";
import { readForm } from "../../app/readForm";
import { Button, Card, ErrorMessage, TextField } from "../../components/ui";

function LeaveCard({ doctorId }: { doctorId: string }) {
  const { data: settings } = api.useSettingsQuery();
  const { data: leaves, error } = api.useLeavesQuery(doctorId);
  const [add, addition] = api.useAddLeaveMutation();
  const [remove, removal] = api.useDeleteLeaveMutation();

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = e.currentTarget;
    const { fromDate, toDate } = readForm(form);
    const { data } = await add({ doctorId, fromDate, toDate });
    if (data) form.reset();
  };

  return (
    <Card className="space-y-4">
      <h2>Leave</h2>
      {leaves?.length === 0 && <p className="text-slate-600">No leave planned.</p>}
      <ul className="space-y-2">
        {leaves?.map(({ id, fromDate, toDate }) => (
          <li key={id} className="flex flex-wrap items-center justify-between gap-2">
            {fromDate === toDate ? formatDate(fromDate) : `${formatDate(fromDate)} to ${formatDate(toDate)}`}
            <Button variant="secondary" onClick={() => remove({ doctorId, id })}>Remove</Button>
          </li>
        ))}
      </ul>
      <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2">
        <TextField label="First day" name="fromDate" type="date" required min={settings?.today} />
        <TextField label="Last day" name="toDate" type="date" required min={settings?.today} />
        <div className="space-y-3 sm:col-span-2">
          <ErrorMessage error={error ?? addition.error ?? removal.error} />
          <Button type="submit" disabled={addition.isLoading}>Add leave</Button>
        </div>
      </form>
    </Card>
  );
}

export default LeaveCard;
