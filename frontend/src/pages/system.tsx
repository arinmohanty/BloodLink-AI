import { Link } from "react-router-dom";
import { Button } from "@/components/ui/button";

export function NotFound() {
  return (
    <Centered code="404" title="Page not found" message="The page you're looking for doesn't exist or has moved.">
      <Button asChild><Link to="/">Back to home</Link></Button>
    </Centered>
  );
}

export function Forbidden() {
  return (
    <Centered code="403" title="Access denied" message="Your account doesn't have permission to view this page.">
      <Button asChild variant="outline"><Link to="/">Back to home</Link></Button>
    </Centered>
  );
}

function Centered({ code, title, message, children }: {
  code: string; title: string; message: string; children: React.ReactNode;
}) {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center gap-3 p-6 text-center">
      <p className="text-6xl font-bold text-primary tabular-nums">{code}</p>
      <h1 className="text-2xl font-semibold">{title}</h1>
      <p className="max-w-sm text-muted-foreground">{message}</p>
      {children}
    </div>
  );
}
