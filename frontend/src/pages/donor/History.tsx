import { useDonorProfile } from "@/features/donor/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { Card, CardContent } from "@/components/ui/card";
import { EmptyState } from "@/components/shared/states";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { formatDate } from "@/lib/format";

// Donation history timeline. The dedicated history endpoint is added with the
// blood-bank collection wiring; for now the profile's last-donation anchors it.
export function DonorHistory() {
  const { data: profile } = useDonorProfile();

  return (
    <div>
      <PageHeader title="Donation history" description="Your contributions over time." />
      {profile?.lastDonationDate ? (
        <Card>
          <CardContent className="p-6">
            <div className="flex items-center gap-3">
              {profile && <BloodGroupChip group={profile.bloodGroup} />}
              <div>
                <p className="font-medium">Most recent donation</p>
                <p className="text-sm text-muted-foreground">{formatDate(profile.lastDonationDate)}</p>
              </div>
            </div>
          </CardContent>
        </Card>
      ) : (
        <EmptyState title="No donations recorded yet" description="Once you donate at a camp or blood bank, your history appears here." />
      )}
    </div>
  );
}
