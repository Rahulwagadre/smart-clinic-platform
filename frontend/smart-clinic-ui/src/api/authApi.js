import apiClient from "./apiClient";

export const signup = (data) => apiClient.post("/api/v1/clinics", data);

export const login = (data) => apiClient.post("/api/v1/auth/login", data);
