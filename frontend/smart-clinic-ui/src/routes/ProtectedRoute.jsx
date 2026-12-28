import { Navigate } from "react-router-dom";
import { getUser } from "../auth/session";

/** Hides pages from the wrong role. The API enforces the real permissions. */
function ProtectedRoute({ children, allowedRoles }) {
  const user = getUser();

  if (!user) {
    return <Navigate to="/" replace />;
  }
  if (!allowedRoles.includes(user.role)) {
    return (
      <main className="card">
        <h1>No access</h1>
        <p>Your role cannot open this page.</p>
      </main>
    );
  }
  return children;
}

export default ProtectedRoute;
