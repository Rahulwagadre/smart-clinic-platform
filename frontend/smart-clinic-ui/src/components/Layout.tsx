import { NavLink, Outlet } from "react-router-dom";
import { ROLE_NAMES } from "../app/format";
import { useAppSelector } from "../app/store";
import type { Role } from "../app/types";
import { useLogout } from "../features/auth/useLogout";
import NotificationMenu from "./NotificationMenu";
import { Button } from "./ui";

const FRONT_DESK: Role[] = ["CLINIC_ADMIN", "RECEPTIONIST"];
const LINKS: { to: string; label: string; roles: Role[] }[] = [
  { to: "/dashboard", label: "Dashboard", roles: ["CLINIC_ADMIN"] },
  { to: "/queue", label: "Queue", roles: ["DOCTOR"] },
  { to: "/appointments", label: "Appointments", roles: [...FRONT_DESK, "DOCTOR"] },
  { to: "/patients", label: "Patients", roles: [...FRONT_DESK, "DOCTOR"] },
  { to: "/invoices", label: "Invoices", roles: FRONT_DESK },
  { to: "/doctors", label: "Doctors", roles: ["CLINIC_ADMIN"] },
  { to: "/staff", label: "Staff", roles: ["CLINIC_ADMIN"] },
  { to: "/settings", label: "Settings", roles: ["CLINIC_ADMIN"] },
];

function Layout() {
  const user = useAppSelector((state) => state.session.user);
  const logout = useLogout();
  if (!user) return null;

  return (
    <>
      <header className="relative border-b border-slate-200 bg-white print:hidden">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
          <strong>{user.clinicName}</strong>
          <nav aria-label="Main" className="flex flex-wrap gap-1">
            {LINKS.filter((link) => link.roles.includes(user.role)).map((link) => (
              <NavLink key={link.to} to={link.to}
                className="rounded-md px-3 py-1.5 hover:bg-slate-100 aria-[current=page]:bg-sky-100 aria-[current=page]:text-sky-900">
                {link.label}
              </NavLink>
            ))}
          </nav>
          <div className="ml-auto flex flex-wrap items-center gap-3">
            <NotificationMenu />
            <span className="text-sm text-slate-600">{user.name} · {ROLE_NAMES[user.role]}</span>
            <NavLink to="/change-password" className="text-sm text-sky-800 underline">Password</NavLink>
            <Button variant="secondary" className="whitespace-nowrap" onClick={logout}>Log out</Button>
          </div>
        </div>
      </header>
      {user.demo && (
        <p className="bg-amber-100 px-4 py-2 text-center text-sm text-amber-950 print:hidden">
          Demo clinic, shared by all visitors. Please don't enter real patient details. It starts afresh every night.
        </p>
      )}
      <main className="mx-auto max-w-6xl px-4 py-6"><Outlet /></main>
    </>
  );
}

export default Layout;
