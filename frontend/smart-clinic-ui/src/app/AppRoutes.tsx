import { Navigate, Route, Routes } from "react-router-dom";
import AppointmentsPage from "../features/appointments/AppointmentsPage";
import BookingPage from "../features/appointments/BookingPage";
import ChangePasswordPage from "../features/auth/ChangePasswordPage";
import LoginPage from "../features/auth/LoginPage";
import RequireLogin from "../features/auth/RequireLogin";
import SignupPage from "../features/auth/SignupPage";
import InvoicePage from "../features/billing/InvoicePage";
import InvoicesPage from "../features/billing/InvoicesPage";
import DashboardPage from "../features/dashboard/DashboardPage";
import DoctorPage from "../features/doctors/DoctorPage";
import DoctorsPage from "../features/doctors/DoctorsPage";
import PatientPage from "../features/patients/PatientPage";
import PatientsPage from "../features/patients/PatientsPage";
import SettingsPage from "../features/settings/SettingsPage";
import StaffPage from "../features/staff/StaffPage";
import QueuePage from "../features/visits/QueuePage";
import VisitPage from "../features/visits/VisitPage";
import Layout from "../components/Layout";
import { HOME_PAGES } from "./format";
import { useAppSelector } from "./store";

function HomeRedirect() {
  const role = useAppSelector((state) => state.session.user?.role);
  return role && <Navigate to={HOME_PAGES[role]} replace />;
}

function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/signup" element={<SignupPage />} />
      <Route element={<RequireLogin />}>
        <Route path="/change-password" element={<ChangePasswordPage />} />
        <Route element={<Layout />}>
          <Route path="/appointments" element={<AppointmentsPage />} />
          <Route path="/patients" element={<PatientsPage />} />
          <Route element={<RequireLogin roles={["DOCTOR"]} />}>
            <Route path="/queue" element={<QueuePage />} />
            <Route path="/visits/:id" element={<VisitPage />} />
            <Route path="/patients/:id" element={<PatientPage />} />
          </Route>
          <Route element={<RequireLogin roles={["CLINIC_ADMIN", "RECEPTIONIST"]} />}>
            <Route path="/appointments/new" element={<BookingPage />} />
            <Route path="/invoices" element={<InvoicesPage />} />
            <Route path="/invoices/:id" element={<InvoicePage />} />
          </Route>
          <Route element={<RequireLogin roles={["CLINIC_ADMIN"]} />}>
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/staff" element={<StaffPage />} />
            <Route path="/doctors" element={<DoctorsPage />} />
            <Route path="/doctors/:id" element={<DoctorPage />} />
            <Route path="/settings" element={<SettingsPage />} />
          </Route>
        </Route>
      </Route>
      <Route element={<RequireLogin />}>
        <Route path="*" element={<HomeRedirect />} />
      </Route>
    </Routes>
  );
}

export default AppRoutes;
