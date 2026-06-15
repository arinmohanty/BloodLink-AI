import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { Droplets, Brain, Siren, HeartHandshake, ArrowRight, Activity, ShieldCheck, TrendingUp, Warehouse, Building2 } from "lucide-react";
import { api } from "@/lib/apiClient";
import { qk } from "@/lib/queryKeys";
import type { PublicStats } from "@/types/api";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";

export function Landing() {
  const { data: stats } = useQuery({
    queryKey: qk.public.stats,
    queryFn: () => api.get<PublicStats>("/public/stats", { auth: false }),
    staleTime: 60_000,
  });

  return (
    <div>
      {/* Hero */}
      <section className="container grid items-center gap-10 py-16 md:grid-cols-2 md:py-24">
        <div className="space-y-6">
          <span className="inline-flex items-center gap-2 rounded-full bg-primary/10 px-3 py-1 text-sm text-primary">
            <Activity className="size-4" /> AI-powered blood logistics
          </span>
          <h1 className="text-4xl font-semibold leading-tight md:text-5xl">
            Every drop, intelligently routed.
          </h1>
          <p className="text-lg text-muted-foreground">
            BloodLink AI connects donors, blood banks and hospitals in real time — forecasting
            demand, predicting shortages, and matching emergency donors in seconds.
          </p>
          <div className="flex flex-wrap gap-3">
            <Button asChild size="lg">
              <Link to="/register">Become a donor <ArrowRight className="size-4" /></Link>
            </Button>
            <Button asChild size="lg" variant="outline">
              <Link to="/emergency-request">Request blood</Link>
            </Button>
          </div>
        </div>
        <div className="rounded-lg border bg-gradient-to-br from-primary/10 to-secondary/10 p-8">
          <div className="grid grid-cols-2 gap-4">
            <Stat label="Registered donors" value={stats?.donors} />
            <Stat label="Units available" value={stats?.unitsAvailable} />
            <Stat label="Hospitals connected" value={stats?.hospitals} />
            <Stat label="Match rate" value="91%" raw />
          </div>
        </div>
      </section>

      {/* Platform overview */}
      <section className="border-t bg-muted/30 py-16">
        <div className="container space-y-10">
          <SectionHeading title="One platform, every stakeholder" subtitle="Register, get matched, save lives." />
          <div className="grid gap-6 md:grid-cols-3">
            <Feature icon={HeartHandshake} title="Donors" text="Check eligibility, find camps, get reminded, and respond to emergencies in one tap." />
            <Feature icon={Warehouse} title="Blood banks" text="Collection-to-distribution pipeline with FEFO inventory, expiry alerts and shortage forecasts." />
            <Feature icon={Building2} title="Hospitals" text="Live cross-bank availability, structured requests with SLA tracking, instant emergency escalation." />
          </div>
        </div>
      </section>

      {/* AI capabilities */}
      <section className="container space-y-10 py-16">
        <SectionHeading title="AI that anticipates" subtitle="Six models working behind every dashboard." />
        <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-4">
          <Feature icon={Siren} title="Emergency matching" text="Ranks compatible, nearby, eligible donors with explainable scores." />
          <Feature icon={TrendingUp} title="Demand forecasting" text="Prophet + XGBoost project weekly, monthly and quarterly demand." />
          <Feature icon={Brain} title="Shortage prediction" text="Days-until-shortage and risk level per blood group, before it bites." />
          <Feature icon={ShieldCheck} title="RAG chatbot" text="Grounded answers on eligibility, donation and compatibility." />
        </div>
      </section>

      {/* CTA */}
      <section className="bg-primary py-16 text-primary-foreground">
        <div className="container flex flex-col items-center gap-4 text-center">
          <h2 className="text-3xl font-semibold">Be the reason someone lives.</h2>
          <p className="max-w-xl text-primary-foreground/80">
            Join thousands of donors making blood available where and when it's needed most.
          </p>
          <Button asChild size="lg" variant="secondary">
            <Link to="/register">Get started</Link>
          </Button>
        </div>
      </section>
    </div>
  );
}

function Stat({ label, value, raw }: { label: string; value?: number | string; raw?: boolean }) {
  return (
    <div className="rounded-lg bg-background p-4">
      <p className="text-3xl font-bold tabular-nums text-primary">
        {value === undefined ? "—" : raw ? value : value.toLocaleString()}
      </p>
      <p className="text-sm text-muted-foreground">{label}</p>
    </div>
  );
}

function SectionHeading({ title, subtitle }: { title: string; subtitle: string }) {
  return (
    <div className="space-y-2 text-center">
      <h2 className="text-3xl font-semibold">{title}</h2>
      <p className="text-muted-foreground">{subtitle}</p>
    </div>
  );
}

function Feature({ icon: Icon, title, text }: { icon: typeof Droplets; title: string; text: string }) {
  return (
    <Card>
      <CardContent className="space-y-2 p-6">
        <Icon className="size-6 text-primary" />
        <h3 className="font-semibold">{title}</h3>
        <p className="text-sm text-muted-foreground">{text}</p>
      </CardContent>
    </Card>
  );
}
