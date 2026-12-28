import axios from "axios";
import { clearSession, getToken } from "../auth/session";

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

apiClient.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// An expired or invalid login sends the user back to the login page.
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 && getToken()) {
      clearSession();
      window.location.assign("/");
    }
    return Promise.reject(error);
  },
);

/** Turns any failed request into text for the user, plus errors for single fields. */
export function readError(error) {
  if (!error.response) {
    return { message: "Cannot reach the server. Please try again.", fieldErrors: {} };
  }
  const { message, fieldErrors } = error.response.data ?? {};
  return { message: message || "Something went wrong", fieldErrors: fieldErrors ?? {} };
}

export default apiClient;
