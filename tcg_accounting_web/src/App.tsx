import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { getSession } from './auth/session';
import { LoginPage } from './pages/LoginPage';
import { ImportsPage, ImportPage } from './pages/ImportsPage';
import { AccountsPage } from './pages/AccountsPage';
import { AppShellLayout } from './layouts/AppShellLayout';
function HomeRoute() {
  return getSession() ? <Navigate to="/accounts" replace /> : <LoginPage />;
}
function Workspace() {
  return getSession() ? <AppShellLayout /> : <Navigate to="/" replace />;
}
export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<HomeRoute />} />
        <Route element={<Workspace />}>
          <Route path="/accounts" element={<AccountsPage />} />
          <Route path="/imports" element={<ImportsPage />} />
          <Route path="/imports/:importId" element={<ImportPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
