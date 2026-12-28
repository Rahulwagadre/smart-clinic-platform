import { useDispatch } from "react-redux";
import { api } from "../../app/api";
import { sessionEnded } from "./sessionSlice";

/** Also clears everything loaded so far, so the next person on this computer cannot see it. */
export function useLogout() {
  const [logout] = api.useLogoutMutation();
  const dispatch = useDispatch();
  return async () => {
    await logout();
    dispatch(sessionEnded());
    dispatch(api.util.resetApiState());
  };
}
