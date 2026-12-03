import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import Dashboard from './pages/dashboard/Dashboard'
import ForgotPassword from './pages/login/ForgotPassword'
import Hero from './pages/hero/Hero'
import Login from './pages/login/Login'
import Register from './pages/register/Register'
import ResetPassword from './pages/login/ResetPassword'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Hero />} />
        <Route path="/login" element={<Login />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/reset-password" element={<ResetPassword />} />
        <Route path="/register" element={<Register />} />
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  )
}

export default App
