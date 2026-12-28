import type { FormEvent } from "react";
import { useDispatch } from "react-redux";
import { useNavigate } from "react-router-dom";
import { api } from "../../app/api";
import { readError } from "../../app/readError";
import { readForm } from "../../app/readForm";
import { useAppSelector } from "../../app/store";
import { Button, ErrorMessage, SmallPage, TextField } from "../../components/ui";
import { sessionStarted } from "./sessionSlice";
import { useLogout } from "./useLogout";

function ChangePasswordPage() {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const logout = useLogout();
  const isFirstLogin = useAppSelector((state) => state.session.user?.mustChangePassword);
  const [changePassword, { isLoading, error }] = api.useChangePasswordMutation();

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const { currentPassword, newPassword } = readForm(e.currentTarget);
    const { data } = await changePassword({ currentPassword, newPassword });
    if (data) {
      dispatch(sessionStarted(data));
      navigate("/appointments");
    }
  };

  return (
    <SmallPage title={isFirstLogin ? "Choose your own password" : "Change password"}>
      <ErrorMessage error={error} />
      <form onSubmit={submit} className="space-y-4">
        <TextField label={isFirstLogin ? "Temporary password" : "Current password"} name="currentPassword"
          type="password" autoComplete="current-password" required />
        <TextField label="New password (at least 8 characters)" name="newPassword" type="password"
          autoComplete="new-password" required minLength={8} maxLength={72}
          error={readError(error)?.fieldErrors.newPassword} />
        <div className="flex gap-2">
          <Button type="submit" disabled={isLoading}>Save password</Button>
          {isFirstLogin
            ? <Button variant="secondary" onClick={logout}>Log out</Button>
            : <Button variant="secondary" onClick={() => navigate(-1)}>Back</Button>}
        </div>
      </form>
    </SmallPage>
  );
}

export default ChangePasswordPage;
