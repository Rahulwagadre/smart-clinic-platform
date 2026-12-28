import type { FormEvent } from "react";
import { useDispatch } from "react-redux";
import { Link, Navigate, useLocation } from "react-router-dom";
import { api } from "../../app/api";
import { readForm } from "../../app/readForm";
import { useAppSelector } from "../../app/store";
import { Button, ErrorMessage, SmallPage, Success, TextField } from "../../components/ui";
import DemoCard from "./DemoCard";
import { sessionStarted } from "./sessionSlice";

function LoginPage() {
  const dispatch = useDispatch();
  const user = useAppSelector((state) => state.session.user);
  const newClinicEmail: string | undefined = useLocation().state?.email;
  const [login, { isLoading, error }] = api.useLoginMutation();

  if (user) return <Navigate to="/" replace />;

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { email, password } = readForm(e.currentTarget);
    const { data } = await login({ email, password });
    if (data) dispatch(sessionStarted(data));
  };

  return (
    <SmallPage title="Log in" intro={<DemoCard />}>
      {newClinicEmail && !error && <Success>Your clinic is ready. Please log in.</Success>}
      <ErrorMessage error={error} />
      <form onSubmit={submit} className="space-y-4">
        <TextField label="Email" name="email" type="email" autoComplete="email" required defaultValue={newClinicEmail} />
        <TextField label="Password" name="password" type="password" autoComplete="current-password" required />
        <Button type="submit" disabled={isLoading}>Log in</Button>
      </form>
      <p>New here? <Link to="/signup" className="text-sky-800 underline">Register your clinic</Link></p>
    </SmallPage>
  );
}

export default LoginPage;
