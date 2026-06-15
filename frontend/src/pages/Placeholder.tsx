import { Card, CardContent } from "@/components/ui/card";
import { Construction } from "lucide-react";

// Stand-in for portal pages delivered in Phase 5 Part 2. The shell, routing,
// guards, providers and shared components around it are real and complete.
export function Placeholder({ title }: { title: string }) {
  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-semibold">{title}</h1>
      <Card>
        <CardContent className="flex flex-col items-center gap-2 py-12 text-center">
          <Construction className="size-8 text-muted-foreground" />
          <p className="font-medium">{title} — coming in Phase 5 Part 2</p>
          <p className="max-w-md text-sm text-muted-foreground">
            This screen's data hooks (React Query + the typed API client) and live
            updates (WebSocket → cache) are wired through the shell already; the page
            body is built out next.
          </p>
        </CardContent>
      </Card>
    </div>
  );
}
