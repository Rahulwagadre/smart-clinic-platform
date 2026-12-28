import { Navigate, Route, Routes } from "react-router-dom";
import AppointmentsPage from "../features/appointments/AppointmentsPage";
import BookingPage from "../features/appointments/BookingPage";
import ChangePasswordPage from "../features/auth/ChangePasswordPage";
import LoginPage from "../features/auth/LoginPage";
import RequireLogin from "../features/auth/RequireLogin";
import SignupPage from "../features/auth/SignupPage";
import DoctorPage from "../features/doctors/DoctorPage";
import DoctorsPage from "../features/doctors/DoctorsPage";
import PatientsPage from "../features/patients/PatientsPage";
import SettingsPage from "../features/settings/SettingsPage";
import StaffPage from "../features/staff/StaffPage";
import Layout from "../components/Layout";

function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/signup" element={<SignupPage />} />
      <Route element={<RequireLogin />}>
        <Route path="/change-password" element={<ChangePasswordPage />} />
        <Route element={<Layout />}>
          <Route path="/appointments" element={<AppointmentsPage />} />
          <Route element={<RequireLogin roles={["CLINIC_ADMIN", "RECEPTIONIST"]} />}>
            <Route path="/appointments/new" element={<BookingPage />} />
            <Route path="/patients" element={<PatientsPage />} />
          </Route>
          <Route element={<RequireLogin roles={["CLINIC_ADMIN"]} />}>
            <Route path="/staff" element={<StaffPage />} />
            <Route path="/doctors" element={<DoctorsPage />} />
            <Route path="/doctors/:id" element={<DoctorPage />} />
            <Route path="/settings" element={<SettingsPage />} />
          </Route>
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/appointments" replace />} />
    </Routes>
  );
}

export default AppRoutes;
