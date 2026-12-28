import apiClient from "./apiClient";

export const getDoctors = () => apiClient.get("/api/v1/doctors");
