import { configureStore } from "@reduxjs/toolkit";
import { useSelector } from "react-redux";
import session from "../features/auth/sessionSlice";
import { api } from "./api";

export const createStore = () =>
  configureStore({
    reducer: { session, [api.reducerPath]: api.reducer },
    middleware: (defaults) => defaults().concat(api.middleware),
  });

export type AppStore = ReturnType<typeof createStore>;
export type RootState = ReturnType<AppStore["getState"]>;

export const useAppSelector = useSelector.withTypes<RootState>();
