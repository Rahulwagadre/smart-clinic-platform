import { useEffect } from "react";
import { useDispatch } from "react-redux";
import { Navigate, Outlet, useLocation } from "react-router-dom";
import { api } from "../../app/api";
import { useAppSelector } from "../../app/store";
import type { Role } from "../../app/types";
import { Loading } from "../../components/ui";
import { sessionEnded, sessionStarted } from "./sessionSlice";

/** Shows the page only to logged-in users with one of the roles. After a page reload it first restores the login. */
function RequireLogin({ roles }: { roles?: Role[] }) {
  const { checked, user } = useAppSelector((state) => state.session);
  const [refresh] = api.useRefreshMutation();
  const dispatch = useDispatch();
  const { pathname } = useLocation();

  useEffect(() => {
    if (checked) return;
    refresh()
      .unwrap()
      .then((session) => dispatch(sessionStarted(session)))
      .catch(() => dispatch(sessionEnded()));
  }, [checked, refresh, dispatch]);

  if (!checked) return <Loading />;
  if (!user) return <Navigate to="/login" replace />;
  if (user.mustChangePassword && pathname !== "/change-password") return <Navigate to="/change-password" replace />;
  if (roles && !roles.includes(user.role)) return <Navigate to="/appointments" replace />;
  return <Outlet />;
}

export default RequireLogin;
