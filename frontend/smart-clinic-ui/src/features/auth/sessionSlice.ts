import { createSlice, type PayloadAction } from "@reduxjs/toolkit";
import type { Session, User } from "../../app/types";

interface SessionState {
  /** False until the first check of the login cookie is done. */
  checked: boolean;
  token: string | null;
  user: User | null;
}

const initialState: SessionState = { checked: false, token: null, user: null };

/** The token is kept only in memory, so a script cannot find it in browser storage. */
const sessionSlice = createSlice({
  name: "session",
  initialState,
  reducers: {
    sessionStarted: (_, { payload }: PayloadAction<Session>) => ({ checked: true, ...payload }),
    sessionEnded: () => ({ checked: true, token: null, user: null }),
  },
});

export const { sessionStarted, sessionEnded } = sessionSlice.actions;
export default sessionSlice.reducer;
