import { Navigate, Route, Routes } from 'react-router';
import ProtectedLayout from './components/ProtectedLayout';
import InboxPage from './pages/InboxPage';
import LoginPage from './pages/LoginPage';
import MessagePage from './pages/MessagePage';
import { LOGIN_PATH } from './lib/navigation';

export default function App() {
  return (
    <Routes>
      <Route path={LOGIN_PATH} element={<LoginPage />} />
      <Route element={<ProtectedLayout />}>
        <Route index element={<InboxPage />} />
        <Route path="mesajlar/:id" element={<MessagePage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
