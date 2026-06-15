import { useDonorProfile, useNearbyCamps } from "@/features/donor/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { Card, CardContent } from "@/components/ui/card";
import { EmptyState } from "@/components/shared/states";
import { MapPin, CalendarClock } from "lucide-react";
import { formatDateTime } from "@/lib/format";

export function DonorCamps() {
  const { data: profile } = useDonorProfile();
  const { data: camps, isLoading } = useNearbyCamps(profile?.city ?? undefined);

  return (
    <div>
      <PageHeader title="Nearby donation camps" description={profile?.city ? `Camps around ${profile.city}` : "Upcoming published camps"} />
      {isLoading ? (
        <div className="grid gap-4 sm:grid-cols-2">
          {Array.from({ length: 4 }).map((_, i) => <div key={i} className="h-32 animate-pulse rounded-lg bg-muted" />)}
        </div>
      ) : camps && camps.length > 0 ? (
        <div className="grid gap-4 sm:grid-cols-2">
          {camps.map((c, i) => (
            <Card key={i}>
              <CardContent className="space-y-2 p-5">
                <h3 className="font-semibold">{c.name}</h3>
                <p className="flex items-center gap-2 text-sm text-muted-foreground">
                  <MapPin className="size-4" /> {c.venue}, {c.city}
                </p>
                <p className="flex items-center gap-2 text-sm text-muted-foreground">
                  <CalendarClock className="size-4" /> {formatDateTime(c.startsAt)}
                </p>
              </CardContent>
            </Card>
          ))}
        </div>
      ) : (
        <EmptyState title="No upcoming camps" description="Check back soon — blood banks publish new camps regularly." />
      )}
    </div>
  );
}
