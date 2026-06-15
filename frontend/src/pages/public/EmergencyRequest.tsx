import { useState } from "react";
import { Link } from "react-router-dom";
import { Siren, CheckCircle2 } from "lucide-react";
import { api, ApiError } from "@/lib/apiClient";
import { ALL_GROUPS } from "@/lib/compatibility";
import type { BloodGroup } from "@/types/api";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";

// Public emergency intake (US-2.4). Returns a tracking code; an operator is
// notified server-side. Rate-limited by the backend filter.
export function EmergencyRequest() {
  const [form, setForm] = useState({
    requesterName: "", requesterPhone: "", city: "", hospitalName: "",
    bloodGroup: "O+" as BloodGroup, unitsRequested: 1,
  });
  const [tracking, setTracking] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await api.post<{ trackingCode: string; message: string }>(
        "/public/emergency-requests", form, { auth: false });
      setTracking(res.trackingCode);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Could not submit request");
    } finally {
      setLoading(false);
    }
  };

  if (tracking) {
    return (
      <div className="container max-w-md py-16 text-center">
        <CheckCircle2 className="mx-auto size-12 text-success" />
        <h1 className="mt-4 text-2xl font-semibold">Request received</h1>
        <p className="mt-2 text-muted-foreground">An emergency operator has been notified.</p>
        <p className="mt-4 rounded-md bg-muted p-4 font-mono text-lg">{tracking}</p>
        <p className="mt-2 text-sm text-muted-foreground">Save this code to track your request status.</p>
        <Button asChild className="mt-6"><Link to={`/track/${tracking}`}>Track status</Link></Button>
      </div>
    );
  }

  return (
    <div className="container max-w-lg space-y-6 py-12">
      <div className="flex items-center gap-3">
        <Siren className="size-8 text-destructive" />
        <div>
          <h1 className="text-2xl font-semibold">Emergency blood request</h1>
          <p className="text-sm text-muted-foreground">No account needed. An operator responds immediately.</p>
        </div>
      </div>

      <Card>
        <CardHeader><CardTitle>Request details</CardTitle></CardHeader>
        <CardContent>
          <form onSubmit={submit} className="space-y-4">
            <Field label="Your name">
              <Input required value={form.requesterName}
                onChange={(e) => setForm({ ...form, requesterName: e.target.value })} />
            </Field>
            <Field label="Contact phone">
              <Input required type="tel" placeholder="+91…" value={form.requesterPhone}
                onChange={(e) => setForm({ ...form, requesterPhone: e.target.value })} />
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Blood group">
                <select className="h-10 w-full rounded-md border border-input bg-background px-3 text-sm"
                  value={form.bloodGroup}
                  onChange={(e) => setForm({ ...form, bloodGroup: e.target.value as BloodGroup })}>
                  {ALL_GROUPS.map((g) => <option key={g} value={g}>{g}</option>)}
                </select>
              </Field>
              <Field label="Units needed">
                <Input type="number" min={1} max={20} required value={form.unitsRequested}
                  onChange={(e) => setForm({ ...form, unitsRequested: +e.target.value })} />
              </Field>
            </div>
            <Field label="City">
              <Input required value={form.city}
                onChange={(e) => setForm({ ...form, city: e.target.value })} />
            </Field>
            <Field label="Hospital name">
              <Input required value={form.hospitalName}
                onChange={(e) => setForm({ ...form, hospitalName: e.target.value })} />
            </Field>
            {error && <p className="text-sm text-danger">{error}</p>}
            <Button type="submit" variant="destructive" className="w-full" disabled={loading}>
              {loading ? "Submitting…" : "Submit emergency request"}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return <div className="space-y-1.5"><Label>{label}</Label>{children}</div>;
}
