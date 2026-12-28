import type { FormEvent } from "react";
import { api } from "../../app/api";
import { readForm } from "../../app/readForm";
import { Button, Card, ErrorMessage, Loading, PageTitle, Success, TextField } from "../../components/ui";

function SettingsPage() {
  const { data: settings, error: loadError } = api.useSettingsQuery();
  const [save, { isLoading, isSuccess, error }] = api.useSaveSettingsMutation();

  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { slotDurationMinutes, bufferTimeMinutes } = readForm(e.currentTarget);
    save({ slotDurationMinutes: Number(slotDurationMinutes), bufferTimeMinutes: Number(bufferTimeMinutes) });
  };

  if (loadError) return <ErrorMessage error={loadError} />;
  if (!settings) return <Loading />;
  return (
    <>
      <PageTitle title="Settings" />
      <Card className="max-w-md">
        <form onSubmit={submit} className="space-y-4">
          <TextField label="Appointment length (minutes)" name="slotDurationMinutes" type="number" min={5} max={240}
            required defaultValue={settings.slotDurationMinutes} />
          <TextField label="Gap between appointments (minutes)" name="bufferTimeMinutes" type="number" min={0} max={120}
            required defaultValue={settings.bufferTimeMinutes} />
          <p className="text-sm text-slate-600">
            Changes apply to free times only. Booked appointments stay as they are. Time zone: {settings.timezone}.
          </p>
          <ErrorMessage error={error} />
          {isSuccess && <Success>Settings saved.</Success>}
          <Button type="submit" disabled={isLoading}>Save settings</Button>
        </form>
      </Card>
    </>
  );
}

export default SettingsPage;
