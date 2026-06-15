import { Card, CardContent } from "@/components/ui/card";

// Lightweight content pages. In production these are markdown-driven (CMS-style,
// feature-breakdown E2-F3/F7); here they carry placeholder copy so every public
// route resolves.
function ContentPage({ title, intro, sections }: {
  title: string; intro: string; sections?: { h: string; p: string }[];
}) {
  return (
    <div className="container max-w-3xl space-y-6 py-12">
      <h1 className="text-3xl font-semibold">{title}</h1>
      <p className="text-lg text-muted-foreground">{intro}</p>
      {sections?.map((s) => (
        <Card key={s.h}>
          <CardContent className="space-y-2 p-6">
            <h2 className="text-xl font-semibold">{s.h}</h2>
            <p className="text-muted-foreground">{s.p}</p>
          </CardContent>
        </Card>
      ))}
    </div>
  );
}

export const About = () => (
  <ContentPage title="About BloodLink AI" intro="We're building the intelligent backbone of the blood supply chain."
    sections={[
      { h: "Our mission", p: "Make safe blood available where and when it's needed, using data and AI to eliminate both shortages and wastage." },
      { h: "Why it matters", p: "Today blood logistics runs on phone calls and spreadsheets. BloodLink AI replaces that with real-time visibility and prediction." },
    ]} />
);

export const Services = () => (
  <ContentPage title="Services" intro="A connected ecosystem for donors, blood banks, hospitals and emergency teams."
    sections={[
      { h: "Real-time inventory", p: "Unit-level tracking with expiry and FEFO across every participating blood bank." },
      { h: "AI forecasting", p: "Demand prediction and shortage forecasting per blood group and region." },
      { h: "Emergency response", p: "AI-ranked donor matching and staged alert waves for critical requests." },
    ]} />
);

export const HowItWorks = () => (
  <ContentPage title="How blood donation works" intro="From your arm to a patient — here's the journey."
    sections={[
      { h: "1. Register & check eligibility", p: "Create a donor profile and confirm you can donate using the eligibility checker." },
      { h: "2. Donate at a camp or bank", p: "Each donation (~450 ml) becomes a tracked unit and can help up to three patients." },
      { h: "3. Testing & inventory", p: "Units are screened (HIV, HBV, HCV, syphilis, malaria) before entering available inventory." },
      { h: "4. Matched to need", p: "Units are reserved and distributed to hospitals; you may be alerted for emergencies near you." },
    ]} />
);

export const Faq = () => (
  <ContentPage title="Frequently asked questions" intro="Answers to common donor and recipient questions."
    sections={[
      { h: "How often can I donate?", p: "Whole-blood donors are typically eligible again after about 90 days (the platform's configurable interval)." },
      { h: "Is my contact information shared?", p: "Never directly. The platform mediates all contact; requesters never see your phone number." },
      { h: "What if I'm deferred?", p: "You'll see the reason and, when applicable, the date you become eligible again." },
    ]} />
);

export const Contact = () => (
  <ContentPage title="Contact us" intro="Questions, partnerships or support — reach out."
    sections={[
      { h: "Emergency hotline", p: "For urgent blood needs, use the Emergency Request form — an operator is notified immediately." },
      { h: "General enquiries", p: "Email contact@bloodlink.ai and we'll respond within one business day." },
    ]} />
);

export const Blog = () => (
  <ContentPage title="Blog" intro="Stories, awareness and updates from the BloodLink AI community."
    sections={[
      { h: "Coming soon", p: "Articles on donation drives, rare blood groups and the technology behind the platform." },
    ]} />
);
