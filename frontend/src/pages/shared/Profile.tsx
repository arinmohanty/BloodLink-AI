import { useAuth } from "@/app/providers/AuthProvider";
import { PageHeader } from "@/components/shared/PageHeader";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { DonorProfileForm } from "@/features/donor/DonorProfileForm";

export function Profile() {
  const { user } = useAuth();
  if (!user) return null;

  return (
    <div className="max-w-2xl">
      <PageHeader title="Profile" description="Your account details." />
      <Card className="mb-6">
        <CardHeader><CardTitle>Account</CardTitle></CardHeader>
        <CardContent className="space-y-2 text-sm">
          <Row label="Name">{user.fullName ?? "—"}</Row>
          <Row label="Email">{user.email}</Row>
          <Row label="Role">{user.role.replace(/_/g, " ").toLowerCase()}</Row>
        </CardContent>
      </Card>

      {user.role === "DONOR" && <DonorProfileForm />}
    </div>
  );
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex items-center justify-between">
      <span className="text-muted-foreground">{label}</span>
      <span className="font-medium">{children}</span>
    </div>
  );
}
