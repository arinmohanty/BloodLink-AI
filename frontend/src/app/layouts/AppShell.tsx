import { useState } from "react";
import { Link, NavLink, Outlet, useNavigate } from "react-router-dom";
import {
  Droplets, LayoutDashboard, History, Tent, Siren, Warehouse, FlaskConical,
  ClipboardList, Users, Megaphone, BarChart3, Brain, ShieldCheck, FileText,
  Settings, LogOut, Menu, Building2, HeartHandshake,
} from "lucide-react";
import { useAuth } from "@/app/providers/AuthProvider";
import type { Role } from "@/types/api";
import { Button } from "@/components/ui/button";
import { ThemeToggle } from "@/components/shared/ThemeToggle";
import { NotificationBell } from "@/components/shared/NotificationBell";
import { cn } from "@/lib/utils";

interface NavItem {
  to: string;
  label: string;
  icon: typeof LayoutDashboard;
}

// Per-role sidebar (component-hierarchy.md §3). Order matters: most-used first.
const NAV_BY_ROLE: Record<Role, NavItem[]> = {
  DONOR: [
    { to: "/donor", label: "Dashboard", icon: LayoutDashboard },
    { to: "/donor/history", label: "Donation History", icon: History },
    { to: "/donor/camps", label: "Camps", icon: Tent },
    { to: "/donor/alerts", label: "Alerts", icon: Siren },
  ],
  HOSPITAL_ADMIN: [
    { to: "/hospital", label: "Dashboard", icon: LayoutDashboard },
    { to: "/hospital/requests", label: "Requests", icon: ClipboardList },
    { to: "/hospital/availability", label: "Availability", icon: Droplets },
    { to: "/analytics", label: "Analytics", icon: BarChart3 },
  ],
  BLOOD_BANK_ADMIN: [
    { to: "/bank", label: "Dashboard", icon: LayoutDashboard },
    { to: "/bank/inventory", label: "Inventory", icon: Warehouse },
    { to: "/bank/collections", label: "Collections", icon: HeartHandshake },
    { to: "/bank/testing", label: "Testing", icon: FlaskConical },
    { to: "/bank/requests", label: "Requests", icon: ClipboardList },
    { to: "/bank/camps", label: "Camps", icon: Tent },
    { to: "/bank/campaigns", label: "Campaigns", icon: Megaphone },
    { to: "/analytics", label: "Analytics", icon: BarChart3 },
    { to: "/ai-insights", label: "AI Insights", icon: Brain },
  ],
  EMERGENCY_OPERATOR: [
    { to: "/emergency", label: "Emergency Center", icon: Siren },
    { to: "/hospital/availability", label: "Availability", icon: Droplets },
    { to: "/analytics", label: "Analytics", icon: BarChart3 },
  ],
  SUPER_ADMIN: [
    { to: "/admin", label: "Dashboard", icon: LayoutDashboard },
    { to: "/admin/users", label: "Users", icon: Users },
    { to: "/admin/tenants", label: "Banks & Hospitals", icon: Building2 },
    { to: "/analytics", label: "Analytics", icon: BarChart3 },
    { to: "/ai-insights", label: "AI Insights", icon: Brain },
    { to: "/admin/audit", label: "Audit Logs", icon: ShieldCheck },
    { to: "/admin/reports", label: "Reports", icon: FileText },
  ],
  PATIENT: [
    { to: "/me/requests", label: "My Requests", icon: ClipboardList },
  ],
};

export function AppShell() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
  if (!user) return null;

  const items = NAV_BY_ROLE[user.role] ?? [];

  const handleLogout = async () => {
    await logout();
    navigate("/login");
  };

  return (
    <div className="flex min-h-screen">
      {/* Sidebar */}
      <aside
        className={cn(
          "fixed inset-y-0 z-50 w-64 border-r bg-card transition-transform md:static md:translate-x-0",
          mobileOpen ? "translate-x-0" : "-translate-x-full",
        )}
      >
        <div className="flex h-16 items-center gap-2 border-b px-6 font-semibold">
          <Droplets className="size-6 text-primary" /> BloodLink AI
        </div>
        <nav className="space-y-1 p-3" aria-label="Primary">
          {items.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              end={to.split("/").length <= 2}
              onClick={() => setMobileOpen(false)}
              className={({ isActive }) =>
                cn(
                  "flex items-center gap-3 rounded-md px-3 py-2 text-sm transition-colors",
                  isActive ? "bg-primary text-primary-foreground" : "text-muted-foreground hover:bg-muted hover:text-foreground",
                )
              }
            >
              <Icon className="size-4" /> {label}
            </NavLink>
          ))}
        </nav>
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-40 bg-black/40 md:hidden" onClick={() => setMobileOpen(false)} aria-hidden />
      )}

      {/* Main column */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-4 border-b bg-background/95 px-4 backdrop-blur md:px-6">
          <Button variant="ghost" size="icon" className="md:hidden" onClick={() => setMobileOpen(true)} aria-label="Open menu">
            <Menu className="size-5" />
          </Button>
          <div className="flex-1" />
          <div className="flex items-center gap-1">
            <NotificationBell />
            <ThemeToggle />
            <Button asChild variant="ghost" size="icon" aria-label="Settings">
              <Link to="/settings"><Settings className="size-5" /></Link>
            </Button>
            <div className="ml-2 hidden text-right sm:block">
              <p className="text-sm font-medium leading-none">{user.fullName ?? user.email}</p>
              <p className="text-xs text-muted-foreground">{user.role.replace(/_/g, " ").toLowerCase()}</p>
            </div>
            <Button variant="ghost" size="icon" onClick={handleLogout} aria-label="Sign out">
              <LogOut className="size-5" />
            </Button>
          </div>
        </header>

        {/* Single polite live region for toasts + debounced WS announcements (a11y §6) */}
        <div id="live-region" aria-live="polite" className="sr-only" />

        <main className="flex-1 p-4 md:p-6">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
