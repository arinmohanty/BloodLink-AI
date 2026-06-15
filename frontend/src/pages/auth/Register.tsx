import { useState } from "react";
import { Link } from "react-router-dom";
import { MailCheck } from "lucide-react";
import { api, ApiError } from "@/lib/apiClient";
import { ALL_GROUPS } from "@/lib/compatibility";
import type { BloodGroup } from "@/types/api";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { cn } from "@/lib/utils";

type RegisterRole = "DONOR" | "PATIENT";

// 3-step wizard (wireframes #3). Role first — admins are onboarded, never self-served.
export function Register() {
  const [step, setStep] = useState(1);
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const [role, setRole] = useState<RegisterRole>("DONOR");
  const [account, setAccount] = useState({ fullName: "", email: "", phone: "", password: "" });
  const [donor, setDonor] = useState({
    bloodGroup: "O+" as BloodGroup, dateOfBirth: "", gender: "MALE",
    weightKg: 60, city: "", district: "", state: "", alertConsent: true, alertRadiusKm: 25,
  });

  const submit = async () => {
    setLoading(true);
    setError(null);
    try {
      await api.post("/auth/register", {
        email: account.email,
        password: account.password,
        fullName: account.fullName,
        phone: account.phone || undefined,
        role,
        donorProfile: role === "DONOR"
          ? { ...donor, latitude: null, longitude: null }
          : undefined,
      }, { auth: false });
      setDone(true);
    } catch (err) {
      if (err instanceof ApiError && err.fieldErrors.length) {
        setError(err.fieldErrors.map((f) => `${f.field}: ${f.message}`).join("; "));
      } else {
        setError(err instanceof ApiError ? err.message : "Registration failed");
      }
    } finally {
      setLoading(false);
    }
  };

  if (done) {
    return (
      <div className="space-y-4 text-center">
        <MailCheck className="mx-auto size-12 text-success" />
        <h1 className="text-2xl font-semibold">Check your email</h1>
        <p className="text-sm text-muted-foreground">
          We've sent a verification link to <strong>{account.email}</strong>. Confirm it to activate your account.
        </p>
        <Button asChild variant="outline"><Link to="/login">Back to sign in</Link></Button>
      </div>
    );
  }

  const totalSteps = role === "DONOR" ? 3 : 2;

  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="text-2xl font-semibold">Create your account</h1>
        <Stepper step={step} total={totalSteps} />
      </div>

      {step === 1 && (
        <div className="space-y-4">
          <p className="text-sm text-muted-foreground">I am a:</p>
          <div className="grid grid-cols-2 gap-3">
            {(["DONOR", "PATIENT"] as RegisterRole[]).map((r) => (
              <button key={r} onClick={() => setRole(r)} aria-pressed={role === r}
                className={cn("rounded-md border p-4 text-left transition-colors",
                  role === r ? "border-primary bg-primary/5" : "hover:bg-muted")}>
                <p className="font-medium capitalize">{r.toLowerCase()}</p>
                <p className="text-xs text-muted-foreground">
                  {r === "DONOR" ? "Give blood, respond to alerts" : "Request blood for a patient"}
                </p>
              </button>
            ))}
          </div>
          <Button className="w-full" onClick={() => setStep(2)}>Continue</Button>
        </div>
      )}

      {step === 2 && (
        <form className="space-y-4" onSubmit={(e) => { e.preventDefault(); role === "DONOR" ? setStep(3) : submit(); }}>
          <Field label="Full name"><Input required value={account.fullName}
            onChange={(e) => setAccount({ ...account, fullName: e.target.value })} /></Field>
          <Field label="Email"><Input type="email" required value={account.email}
            onChange={(e) => setAccount({ ...account, email: e.target.value })} /></Field>
          <Field label="Phone (optional)"><Input type="tel" value={account.phone}
            onChange={(e) => setAccount({ ...account, phone: e.target.value })} /></Field>
          <Field label="Password" hint="≥10 chars with upper, lower & a digit">
            <Input type="password" required value={account.password}
              onChange={(e) => setAccount({ ...account, password: e.target.value })} /></Field>
          {error && <p role="alert" className="text-sm text-danger">{error}</p>}
          <div className="flex gap-2">
            <Button type="button" variant="outline" onClick={() => setStep(1)}>Back</Button>
            <Button type="submit" className="flex-1" disabled={loading}>
              {role === "DONOR" ? "Continue" : loading ? "Creating…" : "Create account"}
            </Button>
          </div>
        </form>
      )}

      {step === 3 && role === "DONOR" && (
        <form className="space-y-4" onSubmit={(e) => { e.preventDefault(); submit(); }}>
          <div className="grid grid-cols-2 gap-3">
            <Field label="Blood group" hint="verified later by a bank">
              <select className="h-10 w-full rounded-md border border-input bg-background px-3 text-sm"
                value={donor.bloodGroup}
                onChange={(e) => setDonor({ ...donor, bloodGroup: e.target.value as BloodGroup })}>
                {ALL_GROUPS.map((g) => <option key={g} value={g}>{g}</option>)}
              </select>
            </Field>
            <Field label="Date of birth"><Input type="date" required value={donor.dateOfBirth}
              onChange={(e) => setDonor({ ...donor, dateOfBirth: e.target.value })} /></Field>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Field label="Gender">
              <select className="h-10 w-full rounded-md border border-input bg-background px-3 text-sm"
                value={donor.gender} onChange={(e) => setDonor({ ...donor, gender: e.target.value })}>
                <option value="MALE">Male</option><option value="FEMALE">Female</option><option value="OTHER">Other</option>
              </select>
            </Field>
            <Field label="Weight (kg)"><Input type="number" min={30} required value={donor.weightKg}
              onChange={(e) => setDonor({ ...donor, weightKg: +e.target.value })} /></Field>
          </div>
          <Field label="City"><Input value={donor.city}
            onChange={(e) => setDonor({ ...donor, city: e.target.value })} /></Field>
          <label className="flex items-center gap-3 rounded-md border p-3 text-sm">
            <input type="checkbox" className="size-4 accent-[hsl(var(--primary))]" checked={donor.alertConsent}
              onChange={(e) => setDonor({ ...donor, alertConsent: e.target.checked })} />
            Alert me about nearby emergency blood needs
          </label>
          {error && <p role="alert" className="text-sm text-danger">{error}</p>}
          <div className="flex gap-2">
            <Button type="button" variant="outline" onClick={() => setStep(2)}>Back</Button>
            <Button type="submit" className="flex-1" disabled={loading}>
              {loading ? "Creating…" : "Create account"}
            </Button>
          </div>
        </form>
      )}

      <p className="text-center text-sm text-muted-foreground">
        Already have an account? <Link to="/login" className="text-primary hover:underline">Sign in</Link>
      </p>
    </div>
  );
}

function Stepper({ step, total }: { step: number; total: number }) {
  return (
    <div className="flex items-center gap-2" aria-label={`Step ${step} of ${total}`}>
      {Array.from({ length: total }).map((_, i) => (
        <div key={i} className={cn("h-1.5 flex-1 rounded-full", i < step ? "bg-primary" : "bg-muted")} />
      ))}
    </div>
  );
}

function Field({ label, hint, children }: { label: string; hint?: string; children: React.ReactNode }) {
  return (
    <div className="space-y-1.5">
      <Label>{label}</Label>
      {children}
      {hint && <p className="text-xs text-muted-foreground">{hint}</p>}
    </div>
  );
}
