import { useState } from "react";
import { useRecordCollection } from "@/features/inventory/api";
import type { BloodComponent } from "@/types/api";
import { ApiError } from "@/lib/apiClient";
import { PageHeader } from "@/components/shared/PageHeader";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select } from "@/components/ui/select";
import { CheckCircle2 } from "lucide-react";

const COMPONENTS: BloodComponent[] = ["WHOLE_BLOOD", "RBC", "PLASMA", "PLATELETS"];

// Record a collection → creates a unit that enters TESTING. The unit's blood group
// comes from the verified donor record server-side (not entered here).
export function BankCollections() {
  const record = useRecordCollection();
  const [form, setForm] = useState({
    donorId: "", unitNumber: "", component: "WHOLE_BLOOD" as BloodComponent,
    volumeMl: 450, hemoglobinGDl: 13.5, donationDate: new Date().toISOString().slice(0, 10),
  });
  const [error, setError] = useState<string | null>(null);
  const [okUnit, setOkUnit] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setOkUnit(null);
    try {
      const unit = await record.mutateAsync(form);
      setOkUnit(unit.unitNumber);
      setForm({ ...form, donorId: "", unitNumber: "" });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Could not record collection");
    }
  };

  return (
    <div className="max-w-2xl">
      <PageHeader title="Record collection" description="Logs a donation and creates a unit for testing." />
      {okUnit && (
        <div className="mb-4 flex items-center gap-2 rounded-md border border-success/40 bg-success/5 p-3 text-sm text-success">
          <CheckCircle2 className="size-4" /> Unit {okUnit} created and sent to testing.
        </div>
      )}
      <Card>
        <CardHeader><CardTitle>Collection details</CardTitle></CardHeader>
        <CardContent>
          <form onSubmit={submit} className="space-y-4">
            <Field label="Donor ID" hint="the registered donor's id (group is taken from their verified record)">
              <Input required value={form.donorId} onChange={(e) => setForm({ ...form, donorId: e.target.value })} />
            </Field>
            <Field label="Unit / bag number">
              <Input required value={form.unitNumber} onChange={(e) => setForm({ ...form, unitNumber: e.target.value })} />
            </Field>
            <div className="grid gap-4 sm:grid-cols-3">
              <Field label="Component">
                <Select value={form.component} onChange={(e) => setForm({ ...form, component: e.target.value as BloodComponent })}>
                  {COMPONENTS.map((c) => <option key={c} value={c}>{c.replace("_", " ")}</option>)}
                </Select>
              </Field>
              <Field label="Volume (ml)">
                <Input type="number" min={100} max={600} value={form.volumeMl}
                  onChange={(e) => setForm({ ...form, volumeMl: +e.target.value })} />
              </Field>
              <Field label="Hemoglobin (g/dL)">
                <Input type="number" step="0.1" min={5} max={25} value={form.hemoglobinGDl}
                  onChange={(e) => setForm({ ...form, hemoglobinGDl: +e.target.value })} />
              </Field>
            </div>
            <Field label="Donation date">
              <Input type="date" value={form.donationDate} onChange={(e) => setForm({ ...form, donationDate: e.target.value })} />
            </Field>
            {error && <p role="alert" className="text-sm text-danger">{error}</p>}
            <Button type="submit" disabled={record.isPending}>
              {record.isPending ? "Recording…" : "Record collection"}
            </Button>
          </form>
        </CardContent>
      </Card>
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
