import { useEffect, useState } from "react";
import { useDonorProfile, useUpdateDonorProfile } from "./api";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { CheckCircle2 } from "lucide-react";

// Donor-editable fields only — blood group / last donation / deferrals are
// bank-controlled and intentionally absent (mirrors the backend DTO).
export function DonorProfileForm() {
  const { data: profile } = useDonorProfile();
  const update = useUpdateDonorProfile();
  const [form, setForm] = useState({ city: "", weightKg: 0, alertConsent: true, alertRadiusKm: 25 });
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    if (profile) {
      setForm({
        city: profile.city ?? "",
        weightKg: profile.weightKg ?? 0,
        alertConsent: profile.alertConsent,
        alertRadiusKm: profile.alertRadiusKm,
      });
    }
  }, [profile]);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaved(false);
    await update.mutateAsync(form);
    setSaved(true);
  };

  return (
    <Card>
      <CardHeader><CardTitle>Donor details</CardTitle></CardHeader>
      <CardContent>
        <form onSubmit={submit} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <div className="space-y-1.5">
              <Label>City</Label>
              <Input value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} />
            </div>
            <div className="space-y-1.5">
              <Label>Weight (kg)</Label>
              <Input type="number" min={30} value={form.weightKg}
                onChange={(e) => setForm({ ...form, weightKg: +e.target.value })} />
            </div>
          </div>
          <div className="space-y-1.5">
            <Label>Alert radius (km)</Label>
            <Input type="number" min={1} max={200} value={form.alertRadiusKm}
              onChange={(e) => setForm({ ...form, alertRadiusKm: +e.target.value })} />
          </div>
          <label className="flex items-center gap-3 rounded-md border p-3 text-sm">
            <input type="checkbox" className="size-4 accent-[hsl(var(--primary))]" checked={form.alertConsent}
              onChange={(e) => setForm({ ...form, alertConsent: e.target.checked })} />
            Alert me about nearby emergency blood needs
          </label>
          <div className="flex items-center gap-3">
            <Button type="submit" disabled={update.isPending}>{update.isPending ? "Saving…" : "Save changes"}</Button>
            {saved && <span className="flex items-center gap-1 text-sm text-success"><CheckCircle2 className="size-4" /> Saved</span>}
          </div>
        </form>
      </CardContent>
    </Card>
  );
}
