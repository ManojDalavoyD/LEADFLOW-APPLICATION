import { useMemo, useState } from 'react';
import { setAuthTokenProvider } from '../api/httpClient';
import { AuthContext } from './authContextInstance';

export function AuthProvider({ children }) {
  const [authState, setAuthState] = useState({
    token: null,
    user: null,
  });

  setAuthTokenProvider(() => authState.token);

  const value = useMemo(
    () => ({
      token: authState.token,
      user: authState.user,
      isAuthenticated: Boolean(authState.token && authState.user),
      setSession: (token, user) => setAuthState({ token, user }),
      clearSession: () => setAuthState({ token: null, user: null }),
    }),
    [authState]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
