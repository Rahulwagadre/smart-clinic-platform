import { useState, type FormEvent } from "react";
import { api } from "../../app/api";
import { ROLE_NAMES } from "../../app/format";
import { readError } from "../../app/readError";
import { readForm } from "../../app/readForm";
import type { Role, StaffPassword } from "../../app/types";
import { Button, Card, ErrorMessage, Loading, PageTitle, SelectField, Table, TextField } from "../../components/ui";

function StaffPage() {
  const { data: staff, error: loadError } = api.useStaffQuery();
  const [create, creation] = api.useCreateStaffMutation();
  const [update, change] = api.useUpdateStaffMutation();
  const [resetPassword, reset] = api.useResetPasswordMutation();
  const [newPassword, setNewPassword] = useState<StaffPassword | null>(null);
  const fieldErrors = readError(creation.error)?.fieldErrors;

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = e.currentTarget;
    const { name, email, role } = readForm(form);
    const { data } = await create({ name, email, role: role as Role });
    if (data) {
      setNewPassword(data);
      form.reset();
    }
  };

  const askAndReset = async (id: string, name: string) => {
    if (!window.confirm(`Give ${name} a new temporary password? The old one stops working.`)) return;
    const { data } = await resetPassword(id);
    if (data) setNewPassword(data);
  };

  return (
    <>
      <PageTitle title="Staff" />
      <div className="space-y-5">
        <Card>
          <form onSubmit={submit} className="grid items-start gap-4 sm:grid-cols-3">
            <h2 className="sm:col-span-3">Add a staff member</h2>
            <TextField label="Name" name="name" required maxLength={255} error={fieldErrors?.name} />
            <TextField label="Email" name="email" type="email" required maxLength={255} error={fieldErrors?.email} />
            <SelectField label="Role" name="role">
              <option value="DOCTOR">Doctor</option>
              <option value="RECEPTIONIST">Receptionist</option>
            </SelectField>
            <div className="space-y-3 sm:col-span-3">
              <ErrorMessage error={creation.error} />
              <Button type="submit" disabled={creation.isLoading}>Add staff member</Button>
            </div>
          </form>
        </Card>

        {newPassword && (
          <div role="status" className="rounded-lg border border-amber-300 bg-amber-50 p-4">
            <p>
              Temporary password for {newPassword.staff.email}:{" "}
              <code className="rounded bg-white px-2 py-1 text-lg">{newPassword.temporaryPassword}</code>
            </p>
            <p className="my-2">Pass it on now. It is shown only once, and they choose their own at the first login.</p>
            <Button variant="secondary" onClick={() => setNewPassword(null)}>Hide</Button>
          </div>
        )}

        <ErrorMessage error={loadError ?? change.error ?? reset.error} />
        {!staff && !loadError && <Loading />}
        {staff?.length === 0 && <p>No staff yet. Add your first doctor above.</p>}
        {staff && staff.length > 0 && (
          <Table headings={["Name", "Email", "Role", "Access", "Actions"]}>
            {staff.map(({ id, name, email, role, active }) => (
              <tr key={id}>
                <td>{name}</td>
                <td>{email}</td>
                <td>{ROLE_NAMES[role]}</td>
                <td>{active ? "Active" : "Turned off"}</td>
                <td className="space-x-2 whitespace-nowrap">
                  <Button variant="secondary" onClick={() => askAndReset(id, name)}>Reset password</Button>
                  <Button variant="secondary" onClick={() => update({ id, name, active: !active })}>
                    {active ? "Turn off access" : "Turn on access"}
                  </Button>
                </td>
              </tr>
            ))}
          </Table>
        )}
      </div>
    </>
  );
}

export default StaffPage;
