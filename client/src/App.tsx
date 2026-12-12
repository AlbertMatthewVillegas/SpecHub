import { useEffect } from 'react'
import { BrowserRouter, Navigate, Route, Routes, useNavigate } from 'react-router'
import authService from './services/authservice'
import Dashboard from './pages/dashboard/Dashboard'
import CreateDocument from './pages/documents/CreateDocument'
import DocumentOptions from './pages/documents/DocumentOptions'
import ForgotPassword from './pages/login/ForgotPassword'
import Hero from './pages/hero/Hero'
import Home from './pages/home/Home'
import Login from './pages/login/Login'
import NotFound from './pages/not-found/NotFound'
import Register from './pages/register/Register'
import ResetPassword from './pages/login/ResetPassword'
import ComplianceRules from './pages/compliance/ComplianceRules'
import ComplianceRuleEditor from './pages/compliance/ComplianceRuleEditor'
import ComplianceCheckResults from './pages/compliance/ComplianceCheckResults'
import LazyWordEditor from './pages/word-editor/LazyWordEditor'
import ChangeRequestList from './pages/change-requests/ChangeRequestList'
import ChangeRequestPage from './pages/change-requests/ChangeRequestPage'

function SessionExpiryRedirect() {
  const navigate = useNavigate()

  useEffect(
    () => authService.onSessionExpired(() => navigate('/login', { replace: true })),
    [navigate],
  )

  return null
}

function App() {
  return (
    <BrowserRouter>
      <SessionExpiryRedirect />
      <Routes>
        <Route path="/" element={<Hero />} />
        <Route path="/login" element={<Login />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/reset-password" element={<ResetPassword />} />
        <Route path="/register" element={<Register />} />
        <Route path="/home" element={<Home />} />
        <Route path="/documents/new" element={<CreateDocument />} />
        <Route path="/documents/:documentId/editor" element={<LazyWordEditor />} />
        <Route path="/documents/:documentId/change-requests" element={<ChangeRequestList />} />
        <Route path="/documents/:documentId/change-requests/:changeRequestId" element={<ChangeRequestPage />} />
        <Route path="/document-options/:documentId" element={<DocumentOptions />} />
        <Route path="/compliance" element={<Navigate to="/home" replace />} />
        <Route path="/compliance/:documentId/rules" element={<ComplianceRules />} />
        <Route path="/compliance/:documentId/rules/new" element={<ComplianceRuleEditor />} />
        <Route path="/compliance/:documentId/rules/:ruleId/edit" element={<ComplianceRuleEditor />} />
        <Route path="/compliance/:documentId/checks" element={<ComplianceCheckResults />} />
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="*" element={<NotFound />} />
      </Routes>
    </BrowserRouter>
  )
}

export default App
