const KEY = "smart-clinic-session";

function read() {
  try {
    return JSON.parse(localStorage.getItem(KEY));
  } catch {
    return null;
  }
}

export const saveSession = ({ token, user }) => localStorage.setItem(KEY, JSON.stringify({ token, user }));

export const clearSession = () => localStorage.removeItem(KEY);

export const getToken = () => read()?.token ?? null;

export const getUser = () => read()?.user ?? null;
