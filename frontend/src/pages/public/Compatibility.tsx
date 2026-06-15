import { useState } from "react";
import { ALL_GROUPS, canDonateTo } from "@/lib/compatibility";
import type { BloodGroup } from "@/types/api";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { cn } from "@/lib/utils";

// Interactive guide (wireframes #E2-F4): pick a recipient, see compatible donors.
export function Compatibility() {
  const [recipient, setRecipient] = useState<BloodGroup>("O-");

  return (
    <div className="container space-y-8 py-12">
      <div className="space-y-2 text-center">
        <h1 className="text-3xl font-semibold">Blood Compatibility Guide</h1>
        <p className="text-muted-foreground">
          Select a recipient blood group to see which donor groups are compatible (red cells).
        </p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Recipient</CardTitle>
        </CardHeader>
        <CardContent className="flex flex-wrap gap-2">
          {ALL_GROUPS.map((g) => (
            <button
              key={g}
              onClick={() => setRecipient(g)}
              aria-pressed={recipient === g}
              className={cn(
                "rounded-md border px-4 py-2 text-sm font-semibold transition-colors",
                recipient === g ? "border-primary bg-primary text-primary-foreground" : "hover:bg-muted",
              )}
            >
              {g}
            </button>
          ))}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>
            A patient with <BloodGroupChip group={recipient} /> can receive from:
          </CardTitle>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            {ALL_GROUPS.map((donor) => {
              const ok = canDonateTo(donor, recipient);
              return (
                <div
                  key={donor}
                  className={cn(
                    "flex items-center justify-between rounded-md border p-3",
                    ok ? "border-success/40 bg-success/5" : "opacity-40",
                  )}
                >
                  <span className="font-semibold tabular-nums">{donor}</span>
                  <span className={cn("text-xs font-medium", ok ? "text-success" : "text-muted-foreground")}>
                    {ok ? "✓ compatible" : "✗"}
                  </span>
                </div>
              );
            })}
          </div>
        </CardContent>
      </Card>

      <p className="text-center text-sm text-muted-foreground">
        O− is the universal red-cell donor; AB+ is the universal recipient. This guide covers
        red cells — plasma compatibility runs in the opposite direction.
      </p>
    </div>
  );
}
