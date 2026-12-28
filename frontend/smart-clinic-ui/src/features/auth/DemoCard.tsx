import { useDispatch } from "react-redux";
import { api } from "../../app/api";
import { ROLE_NAMES } from "../../app/format";
import type { DemoAccount } from "../../app/types";
import { Button, Card, ErrorMessage } from "../../components/ui";
import { sessionStarted } from "./sessionSlice";

/** One button per sample login. Shows nothing when the server has no demo. */
function DemoCard() {
  const dispatch = useDispatch();
  const { data: accounts } = api.useDemoAccountsQuery();
  const [demoLogin, { isLoading, error }] = api.useDemoLoginMutation();
  if (!accounts?.length) return null;

  const clinics = new Map<string, DemoAccount[]>();
  for (const account of accounts) {
    clinics.set(account.clinicName, [...(clinics.get(account.clinicName) ?? []), account]);
  }

  const enter = async (userId: string) => {
    const { data } = await demoLogin(userId);
    if (data) dispatch(sessionStarted(data));
  };

  return (
    <Card className="mb-5 space-y-4">
      <h2>Try the demo</h2>
      <p>Pick a role in a sample clinic. No sign-up needed. All data is made up and starts afresh every night.</p>
      {[...clinics].map(([clinicName, clinicAccounts]) => (
        <div key={clinicName}>
          <h3 className="mb-2 font-medium">{clinicName}</h3>
          <div className="flex flex-wrap gap-2">
            {clinicAccounts.map(({ userId, role }) => (
              <Button key={userId} disabled={isLoading} aria-label={`${ROLE_NAMES[role]} at ${clinicName}`}
                onClick={() => enter(userId)}>
                {ROLE_NAMES[role]}
              </Button>
            ))}
          </div>
        </div>
      ))}
      <ErrorMessage error={error} />
    </Card>
  );
}

export default DemoCard;
