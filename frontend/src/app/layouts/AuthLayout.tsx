import { Droplets } from "lucide-react";
import { Outlet } from "react-router-dom";

// Split brand panel (wireframes.md #2). Brand side hidden on mobile.
export function AuthLayout() {
  return (
    <div className="grid min-h-screen lg:grid-cols-[45%_55%]">
      <div className="relative hidden flex-col justify-between bg-primary p-10 text-primary-foreground lg:flex">
        <div className="flex items-center gap-2 text-lg font-semibold">
          <Droplets className="size-6" /> BloodLink AI
        </div>
        <div className="space-y-4">
          <h1 className="text-3xl font-semibold leading-tight">
            Every drop, intelligently routed.
          </h1>
          <p className="max-w-md text-primary-foreground/80">
            AI-powered blood management connecting donors, banks and hospitals in real time.
          </p>
        </div>
        <p className="text-sm text-primary-foreground/70">
          Be the reason someone lives.
        </p>
      </div>
      <div className="flex items-center justify-center p-6">
        <div className="w-full max-w-sm">
          <Outlet />
        </div>
      </div>
    </div>
  );
}
