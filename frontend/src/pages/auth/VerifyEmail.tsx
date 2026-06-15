import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { CheckCircle2, XCircle } from "lucide-react";
import { api } from "@/lib/apiClient";
import { Button } from "@/components/ui/button";

export function VerifyEmail() {
  const [params] = useSearchParams();
  const token = params.get("token") ?? "";
  const [state, setState] = useState<"loading" | "ok" | "error">("loading");

  useEffect(() => {
    if (!token) {
      setState("error");
      return;
    }
    api.post("/auth/verify-email", { token }, { auth: false })
      .then(() => setState("ok"))
      .catch(() => setState("error"));
  }, [token]);

  if (state === "loading") {
    return (
      <div className="flex flex-col items-center gap-3 py-8">
        <div className="size-8 animate-spin rounded-full border-2 border-primary border-t-transparent" />
        <p className="text-sm text-muted-foreground">Verifying…</p>
      </div>
    );
  }

  return (
    <div className="space-y-4 text-center">
      {state === "ok" ? (
        <>
          <CheckCircle2 className="mx-auto size-12 text-success" />
          <h1 className="text-2xl font-semibold">Email verified</h1>
          <p className="text-sm text-muted-foreground">Your account is active. You can sign in now.</p>
          <Button asChild><Link to="/login">Sign in</Link></Button>
        </>
      ) : (
        <>
          <XCircle className="mx-auto size-12 text-danger" />
          <h1 className="text-2xl font-semibold">Verification failed</h1>
          <p className="text-sm text-muted-foreground">
            This link is invalid or expired. Request a new one from the sign-in page.
          </p>
          <Button asChild variant="outline"><Link to="/login">Back to sign in</Link></Button>
        </>
      )}
    </div>
  );
}
