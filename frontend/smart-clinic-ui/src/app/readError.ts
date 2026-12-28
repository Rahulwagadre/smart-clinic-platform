import type { SerializedError } from "@reduxjs/toolkit";
import type { FetchBaseQueryError } from "@reduxjs/toolkit/query";

export type ApiError = FetchBaseQueryError | SerializedError | undefined;

interface ErrorBody {
  message?: string;
  fieldErrors?: Record<string, string>;
}

/** Turns any failed request into text for the user, plus errors for single fields. */
export function readError(error: ApiError): { message: string; fieldErrors: Record<string, string> } | null {
  if (!error) return null;
  if ("status" in error && error.status === "FETCH_ERROR") {
    return { message: "Cannot reach the server. Please try again.", fieldErrors: {} };
  }
  const body = ("data" in error ? error.data : null) as ErrorBody | null;
  return { message: body?.message ?? "Something went wrong. Please try again.", fieldErrors: body?.fieldErrors ?? {} };
}
