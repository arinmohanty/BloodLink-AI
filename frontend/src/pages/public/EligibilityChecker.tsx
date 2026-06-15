import { useState } from "react";
import { api, ApiError } from "@/lib/apiClient";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";

interface Result {
  verdict: string;
  nextEligibleDate: string | null;
  reasons: string[];
  disclaimer: string;
}

// Anonymous eligibility quiz → hits /public/eligibility-check (same rule engine
// as the donor portal). No account required (US-2.2).
export function EligibilityChecker() {
  const [form, setForm] = useState({
    age: 25, weightKg: 65, lastDonationDate: "",
    feelingHealthyToday: true, recentTattooOrPiercing3Months: false, recentMajorSurgery6Months: false,
  });
  const [result, setResult] = useState<Result | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await api.post<Result>("/public/eligibility-check", {
        ...form,
        lastDonationDate: form.lastDonationDate || null,
      }, { auth: false });
      setResult(res);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="container max-w-2xl space-y-6 py-12">
      <div className="space-y-2 text-center">
        <h1 className="text-3xl font-semibold">Can you donate?</h1>
        <p className="text-muted-foreground">A quick check — no account needed.</p>
      </div>

      <Card>
        <CardHeader><CardTitle>Eligibility quiz</CardTitle></CardHeader>
        <CardContent>
          <form onSubmit={submit} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Age">
                <Input type="number" min={16} max={100} required value={form.age}
                  onChange={(e) => setForm({ ...form, age: +e.target.value })} />
              </Field>
              <Field label="Weight (kg)">
                <Input type="number" min={30} max={250} required value={form.weightKg}
                  onChange={(e) => setForm({ ...form, weightKg: +e.target.value })} />
              </Field>
            </div>
            <Field label="Last donation date (if any)">
              <Input type="date" value={form.lastDonationDate}
                onChange={(e) => setForm({ ...form, lastDonationDate: e.target.value })} />
            </Field>
            <Check label="I feel healthy today" checked={form.feelingHealthyToday}
              onChange={(v) => setForm({ ...form, feelingHealthyToday: v })} />
            <Check label="Tattoo or piercing in the last 3 months" checked={form.recentTattooOrPiercing3Months}
              onChange={(v) => setForm({ ...form, recentTattooOrPiercing3Months: v })} />
            <Check label="Major surgery in the last 6 months" checked={form.recentMajorSurgery6Months}
              onChange={(v) => setForm({ ...form, recentMajorSurgery6Months: v })} />
            <Button type="submit" className="w-full" disabled={loading}>
              {loading ? "Checking…" : "Check eligibility"}
            </Button>
          </form>
        </CardContent>
      </Card>

      {error && <p className="text-center text-sm text-danger">{error}</p>}

      {result && (
        <Card>
          <CardHeader className="flex-row items-center justify-between space-y-0">
            <CardTitle>Result</CardTitle>
            <StatusBadge status={result.verdict} />
          </CardHeader>
          <CardContent className="space-y-3">
            {result.nextEligibleDate && (
              <p className="text-sm">Earliest eligible date: <strong>{result.nextEligibleDate}</strong></p>
            )}
            <ul className="list-inside list-disc space-y-1 text-sm text-muted-foreground">
              {result.reasons.map((r, i) => <li key={i}>{r}</li>)}
            </ul>
            <p className="rounded-md bg-muted p-3 text-xs text-muted-foreground">{result.disclaimer}</p>
          </CardContent>
        </Card>
      )}
    </div>
  );
}

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="space-y-1.5">
      <Label>{label}</Label>
      {children}
    </div>
  );
}

function Check({ label, checked, onChange }: { label: string; checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <label className="flex items-center gap-3 rounded-md border p-3 text-sm">
      <input type="checkbox" className="size-4 accent-[hsl(var(--primary))]" checked={checked}
        onChange={(e) => onChange(e.target.checked)} />
      {label}
    </label>
  );
}
