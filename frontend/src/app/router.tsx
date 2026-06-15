import { lazy, Suspense, type ReactNode } from "react";
import { createBrowserRouter, Navigate } from "react-router-dom";
import { PublicShell } from "./layouts/PublicShell";
import { AuthLayout } from "./layouts/AuthLayout";
import { AppShell } from "./layouts/AppShell";
import { RequireAuth } from "./RequireAuth";

import { Landing } from "@/pages/public/Landing";
import { Compatibility } from "@/pages/public/Compatibility";
import { EligibilityChecker } from "@/pages/public/EligibilityChecker";
import { EmergencyRequest } from "@/pages/public/EmergencyRequest";
import { TrackRequest } from "@/pages/public/TrackRequest";
import { About, Services, HowItWorks, Faq, Contact, Blog } from "@/pages/public/content";

import { Login } from "@/pages/auth/Login";
import { Register } from "@/pages/auth/Register";
import { ForgotPassword, ResetPassword } from "@/pages/auth/PasswordReset";
import { VerifyEmail } from "@/pages/auth/VerifyEmail";

import { DonorDashboard } from "@/pages/donor/Dashboard";
import { DonorAlerts } from "@/pages/donor/Alerts";
import { DonorCamps } from "@/pages/donor/Camps";
import { DonorHistory } from "@/pages/donor/History";
import { HospitalDashboard } from "@/pages/hospital/Dashboard";
import { HospitalRequests } from "@/pages/hospital/Requests";
import { RequestDetail } from "@/pages/hospital/RequestDetail";
import { Availability } from "@/pages/hospital/Availability";
import { BankDashboard } from "@/pages/bank/Dashboard";
import { BankInventory } from "@/pages/bank/Inventory";
import { BankCollections } from "@/pages/bank/Collections";
import { BankTesting } from "@/pages/bank/Testing";
import { BankRequestInbox } from "@/pages/bank/RequestInbox";
import { EmergencyCenter } from "@/pages/emergency/Center";
import { NotificationsPage } from "@/pages/shared/Notifications";
import { Profile } from "@/pages/shared/Profile";
import { Settings } from "@/pages/shared/Settings";
import { Placeholder } from "@/pages/Placeholder";
import { NotFound, Forbidden } from "@/pages/system";

// Analytics + AI insights pull in Recharts (~250 KB); lazy-load them so the chart
// library is fetched only when a user opens those screens, keeping the initial
// bundle lean (Vite emits a separate chunk per lazy boundary).
const Analytics = lazy(() => import("@/pages/shared/Analytics").then((m) => ({ default: m.Analytics })));
const AiInsights = lazy(() => import("@/pages/shared/AiInsights").then((m) => ({ default: m.AiInsights })));

const ph = (title: string) => <Placeholder title={title} />;

function Lazy({ children }: { children: ReactNode }) {
  return (
    <Suspense fallback={<div className="h-64 animate-pulse rounded-lg bg-muted" />}>
      {children}
    </Suspense>
  );
}

export const router = createBrowserRouter([
  {
    element: <PublicShell />,
    children: [
      { path: "/", element: <Landing /> },
      { path: "/about", element: <About /> },
      { path: "/services", element: <Services /> },
      { path: "/how-it-works", element: <HowItWorks /> },
      { path: "/compatibility", element: <Compatibility /> },
      { path: "/eligibility", element: <EligibilityChecker /> },
      { path: "/faq", element: <Faq /> },
      { path: "/contact", element: <Contact /> },
      { path: "/blog", element: <Blog /> },
      { path: "/emergency-request", element: <EmergencyRequest /> },
      { path: "/track/:code", element: <TrackRequest /> },
    ],
  },
  {
    element: <AuthLayout />,
    children: [
      { path: "/login", element: <Login /> },
      { path: "/register", element: <Register /> },
      { path: "/forgot-password", element: <ForgotPassword /> },
      { path: "/reset-password", element: <ResetPassword /> },
      { path: "/verify-email", element: <VerifyEmail /> },
    ],
  },

  // Donor portal
  {
    element: <RequireAuth roles={["DONOR"]}><AppShell /></RequireAuth>,
    children: [
      { path: "/donor", element: <DonorDashboard /> },
      { path: "/donor/history", element: <DonorHistory /> },
      { path: "/donor/camps", element: <DonorCamps /> },
      { path: "/donor/alerts", element: <DonorAlerts /> },
    ],
  },
  // Hospital portal
  {
    element: <RequireAuth roles={["HOSPITAL_ADMIN"]}><AppShell /></RequireAuth>,
    children: [
      { path: "/hospital", element: <HospitalDashboard /> },
      { path: "/hospital/requests", element: <HospitalRequests /> },
      { path: "/hospital/requests/:id", element: <RequestDetail /> },
      { path: "/hospital/availability", element: <Availability /> },
    ],
  },
  // Blood bank portal
  {
    element: <RequireAuth roles={["BLOOD_BANK_ADMIN"]}><AppShell /></RequireAuth>,
    children: [
      { path: "/bank", element: <BankDashboard /> },
      { path: "/bank/inventory", element: <BankInventory /> },
      { path: "/bank/collections", element: <BankCollections /> },
      { path: "/bank/testing", element: <BankTesting /> },
      { path: "/bank/requests", element: <BankRequestInbox /> },
      { path: "/bank/camps", element: ph("Camp Management") },
      { path: "/bank/campaigns", element: ph("Campaign Management (Phase 6 — AI-driven)") },
    ],
  },
  // Emergency operator
  {
    element: <RequireAuth roles={["EMERGENCY_OPERATOR"]}><AppShell /></RequireAuth>,
    children: [{ path: "/emergency", element: <EmergencyCenter /> }],
  },
  // Super admin
  {
    element: <RequireAuth roles={["SUPER_ADMIN"]}><AppShell /></RequireAuth>,
    children: [
      { path: "/admin", element: ph("Admin Dashboard") },
      { path: "/admin/users", element: ph("User Management") },
      { path: "/admin/tenants", element: ph("Banks & Hospitals") },
      { path: "/admin/audit", element: ph("Audit Logs") },
      { path: "/admin/reports", element: ph("Reports & Export") },
    ],
  },
  // Patient
  {
    element: <RequireAuth roles={["PATIENT"]}><AppShell /></RequireAuth>,
    children: [{ path: "/me/requests", element: ph("My Requests") }],
  },
  // Shared authenticated routes (role-scoped data inside)
  {
    element: <RequireAuth><AppShell /></RequireAuth>,
    children: [
      { path: "/analytics", element: <Lazy><Analytics /></Lazy> },
      { path: "/ai-insights", element: <Lazy><AiInsights /></Lazy> },
      { path: "/profile", element: <Profile /> },
      { path: "/settings", element: <Settings /> },
      { path: "/notifications", element: <NotificationsPage /> },
    ],
  },

  { path: "/forbidden", element: <Forbidden /> },
  { path: "/404", element: <NotFound /> },
  { path: "*", element: <Navigate to="/404" replace /> },
]);
