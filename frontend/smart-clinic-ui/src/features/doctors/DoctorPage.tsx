import type { FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { api } from "../../app/api";
import { readError } from "../../app/readError";
import { readForm } from "../../app/readForm";
import type { Doctor } from "../../app/types";
import { Button, Card, ErrorMessage, Loading, PageTitle, Success, TextField } from "../../components/ui";
import LeaveCard from "./LeaveCard";
import WeeklyHoursCard from "./WeeklyHoursCard";

function DoctorPage() {
  const { id } = useParams();
  const { data: doctors, error } = api.useDoctorsQuery();
  const doctor = doctors?.find((item) => item.id === id);

  if (error) return <ErrorMessage error={error} />;
  if (!doctors) return <Loading />;
  if (!doctor) return <p>Doctor not found. <Link to="/doctors" className="text-sky-800 underline">All doctors</Link></p>;
  return (
    <>
      <PageTitle title={doctor.name}>
        <Link to="/doctors" className="text-sky-800 underline">All doctors</Link>
      </PageTitle>
      <div className="grid items-start gap-5 lg:grid-cols-2">
        <div className="lg:col-span-2"><WeeklyHoursCard doctorId={doctor.id} /></div>
        <ProfileCard doctor={doctor} />
        <LeaveCard doctorId={doctor.id} />
      </div>
    </>
  );
}

function ProfileCard({ doctor }: { doctor: Doctor }) {
  const [save, { isLoading, isSuccess, error }] = api.useUpdateDoctorMutation();
  const fieldErrors = readError(error)?.fieldErrors;

  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { specialization, consultationFee } = readForm(e.currentTarget);
    save({ id: doctor.id, specialization, consultationFee: Number(consultationFee) });
  };

  return (
    <Card>
      <form onSubmit={submit} className="space-y-4">
        <h2>Profile</h2>
        <TextField label="Specialization" name="specialization" required maxLength={255}
          defaultValue={doctor.specialization} error={fieldErrors?.specialization} />
        <TextField label="Consultation fee (₹)" name="consultationFee" type="number" min={0} step="0.01" required
          defaultValue={doctor.consultationFee} error={fieldErrors?.consultationFee} />
        <ErrorMessage error={error} />
        {isSuccess && <Success>Profile saved.</Success>}
        <Button type="submit" disabled={isLoading}>Save profile</Button>
      </form>
    </Card>
  );
}

export default DoctorPage;
