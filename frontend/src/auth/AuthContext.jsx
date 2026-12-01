import { useCallback, useEffect, useMemo, useState } from 'react';
import { fetchCurrentUserApi, loginApi } from '../api/authApi';
import { setAuthTokenProvider } from '../api/httpClient';
import { AuthContext } from './authContextInstance';

const SESSION_TOKEN_KEY = 'leadflow_session_token';

function readStoredToken() {
  try {
    return window.sessionStorage.getItem(SESSION_TOKEN_KEY);
  } catch {
    return null;
  }
}

function writeStoredToken(token) {
  try {
    if (token) {
      window.sessionStorage.setItem(SESSION_TOKEN_KEY, token);
    } else {
      window.sessionStorage.removeItem(SESSION_TOKEN_KEY);
    }
  } catch {
    // Ignore storage errors in restricted contexts
  }
}

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => readStoredToken());
  const [user, setUser] = useState(null);
  const [initializing, setInitializing] = useState(() => Boolean(readStoredToken()));

  setAuthTokenProvider(() => token);

  const clearSession = useCallback(() => {
    writeStoredToken(null);
    setAuthTokenProvider(() => null);
    setToken(null);
    setUser(null);
    setInitializing(false);
  }, []);

  const setSession = useCallback((nextToken, nextUser) => {
    writeStoredToken(nextToken);
    setAuthTokenProvider(() => nextToken);
    setToken(nextToken);
    setUser(nextUser);
    setInitializing(false);
  }, []);

  const login = useCallback(
    async (credentials) => {
      const data = await loginApi(credentials);
      setSession(data.token, data.user);
      return data;
    },
    [setSession]
  );

  useEffect(() => {
    let cancelled = false;
    if (!token || user) {
      setInitializing(false);
      return undefined;
    }

    fetchCurrentUserApi()
      .then((profile) => {
        if (!cancelled) {
          setUser(profile);
        }
      })
      .catch(() => {
        if (!cancelled) {
          clearSession();
        }
      })
      .finally(() => {
        if (!cancelled) {
          setInitializing(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [token, user, clearSession]);

  const value = useMemo(
    () => ({
      token,
      user,
      initializing,
      isAuthenticated: Boolean(token && user),
      login,
      setSession,
      clearSession,
    }),
    [token, user, initializing, login, setSession, clearSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
