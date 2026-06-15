import { Link } from "react-router-dom";
import { Droplets, CalendarClock, HeartHandshake, ShieldCheck, Siren } from "lucide-react";
import { useDonorProfile, useEligibility, useDonorAlerts, useRespondToAlert } from "@/features/donor/api";
import { KpiCard } from "@/components/shared/KpiCard";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { PageHeader } from "@/components/shared/PageHeader";
import { formatDate } from "@/lib/format";

export function DonorDashboard() {
  const { data: profile } = useDonorProfile();
  const { data: eligibility } = useEligibility();
  const { data: alerts } = useDonorAlerts(0);
  const respond = useRespondToAlert();

  const pendingAlerts = alerts?.content.filter((a) => a.response === "PENDING") ?? [];
  const totalDonations = 0; // donation history endpoint wired in a later iteration

  return (
    <div>
      <PageHeader title="Your donor dashboard" description="Your eligibility, impact and alerts at a glance." />

      {/* Eligibility hero */}
      <Card className="mb-6 border-l-4 border-l-primary">
        <CardContent className="flex flex-col gap-4 p-6 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <ShieldCheck className="size-5 text-primary" />
              <span className="text-sm font-medium text-muted-foreground">Eligibility status</span>
            </div>
            {eligibility ? (
              <>
                <StatusBadge status={eligibility.verdict} className="text-sm" />
                {eligibility.nextEligibleDate && (
                  <p className="text-sm text-muted-foreground">
                    Eligible again on {formatDate(eligibility.nextEligibleDate)}
                  </p>
                )}
                <ul className="mt-1 text-sm text-muted-foreground">
                  {eligibility.reasons.slice(0, 2).map((r, i) => <li key={i}>· {r}</li>)}
                </ul>
              </>
            ) : (
              <div className="h-6 w-32 animate-pulse rounded bg-muted" />
            )}
          </div>
          <Button asChild>
            <Link to="/donor/camps"><CalendarClock className="size-4" /> Find a camp near me</Link>
          </Button>
        </CardContent>
      </Card>

      {/* KPIs */}
      <div className="mb-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCard label="Total donations" value={totalDonations} icon={<HeartHandshake className="size-5" />} />
        <KpiCard label="Lives impacted" value={totalDonations * 3} hint="≈ 3 patients per donation" />
        <KpiCard label="Last donation" value={profile?.lastDonationDate ? formatDate(profile.lastDonationDate) : "—"} />
        <KpiCard
          label="Blood group"
          value={profile ? <BloodGroupChip group={profile.bloodGroup} /> : "—"}
          hint={profile?.bloodGroupVerified ? "✓ verified" : "pending verification"}
        />
      </div>

      {/* Active alerts */}
      {pendingAlerts.length > 0 && (
        <Card className="mb-6 border-danger/40 bg-danger/5">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-danger">
              <Siren className="size-5" /> Active emergency alerts
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            {pendingAlerts.map((a) => (
              <div key={a.alertId} className="flex flex-col gap-2 rounded-md border bg-background p-3 sm:flex-row sm:items-center sm:justify-between">
                <p className="text-sm">A patient near you urgently needs blood. Can you help?</p>
                <div className="flex gap-2">
                  <Button size="sm" disabled={respond.isPending}
                    onClick={() => respond.mutate({ alertId: a.alertId, response: "ACCEPTED" })}>
                    Accept
                  </Button>
                  <Button size="sm" variant="outline" disabled={respond.isPending}
                    onClick={() => respond.mutate({ alertId: a.alertId, response: "DECLINED" })}>
                    Decline
                  </Button>
                </div>
              </div>
            ))}
          </CardContent>
        </Card>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader><CardTitle className="flex items-center gap-2"><Droplets className="size-5 text-primary" /> Quick actions</CardTitle></CardHeader>
          <CardContent className="grid grid-cols-2 gap-3">
            <Button asChild variant="outline"><Link to="/donor/camps">Browse camps</Link></Button>
            <Button asChild variant="outline"><Link to="/donor/alerts">My alerts</Link></Button>
            <Button asChild variant="outline"><Link to="/donor/history">Donation history</Link></Button>
            <Button asChild variant="outline"><Link to="/profile">Edit profile</Link></Button>
          </CardContent>
        </Card>
        <Card>
          <CardHeader><CardTitle>Why your blood matters</CardTitle></CardHeader>
          <CardContent className="text-sm text-muted-foreground">
            Every whole-blood donation can help up to three patients. Keep your profile and
            location current so we can alert you when someone nearby needs your blood group.
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
