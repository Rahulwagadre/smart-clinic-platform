import { Link } from "react-router-dom";

function NotFoundPage() {
  return (
    <main className="card">
      <h1>Page not found</h1>
      <p><Link to="/">Go to the start page</Link></p>
    </main>
  );
}

export default NotFoundPage;
