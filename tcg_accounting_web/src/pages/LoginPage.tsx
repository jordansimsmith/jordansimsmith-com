import { useState } from 'react';
import { Alert } from '@mantine/core';
import { Login } from '@jordansimsmith_com/ui';
import type { LoginValues } from '@jordansimsmith_com/ui';
import { useNavigate } from 'react-router-dom';
import { apiClient } from '../api/client';
import { ApiError } from '../api/error';
import { setSession, clearSession } from '../auth/session';
export function LoginPage() {
  const navigate = useNavigate();
  const [error, setError] = useState<string | null>(null);
  async function login(values: LoginValues) {
    setError(null);
    setSession(values.username.trim(), values.password);
    try {
      await apiClient.findFinancialYears();
      navigate('/accounts', { replace: true });
    } catch (error) {
      clearSession();
      setError(
        error instanceof ApiError && [401, 403].includes(error.status)
          ? 'Invalid username or password.'
          : 'Unable to reach your accounts. Please try again.',
      );
    }
  }
  return (
    <>
      <Login appTitle="TCG accounting" onSubmit={login} />
      {error && (
        <Alert
          color="red"
          role="alert"
          pos="fixed"
          bottom={16}
          left={16}
          right={16}
          mx="auto"
          maw={420}
        >
          {error}
        </Alert>
      )}
    </>
  );
}
