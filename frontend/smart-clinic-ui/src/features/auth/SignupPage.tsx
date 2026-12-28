import type { FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api } from "../../app/api";
import { readError } from "../../app/readError";
import { readForm } from "../../app/readForm";
import { Button, ErrorMessage, SmallPage, TextField } from "../../components/ui";

function SignupPage() {
  const navigate = useNavigate();
  const [signup, { isLoading, error }] = api.useSignupMutation();
  const fieldErrors = readError(error)?.fieldErrors;

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { clinicName, email, password, phone } = readForm(e.currentTarget);
    const result = await signup({ clinicName, email, password, phone });
    if (!result.error) navigate("/login", { state: { email } });
  };

  return (
    <SmallPage title="Register your clinic">
      <ErrorMessage error={error} />
      <form onSubmit={submit} className="space-y-4">
        <TextField label="Clinic name" name="clinicName" autoComplete="organization" required maxLength={255}
          error={fieldErrors?.clinicName} />
        <TextField label="Admin email" name="email" type="email" autoComplete="email" required
          error={fieldErrors?.email} />
        <TextField label="Password (at least 8 characters)" name="password" type="password" autoComplete="new-password"
          required minLength={8} maxLength={72} error={fieldErrors?.password} />
        <TextField label="Phone" name="phone" type="tel" autoComplete="tel" required maxLength={20}
          error={fieldErrors?.phone} />
        <Button type="submit" disabled={isLoading}>Register clinic</Button>
      </form>
      <p>Already registered? <Link to="/login" className="text-sky-800 underline">Log in</Link></p>
    </SmallPage>
  );
}

export default SignupPage;
