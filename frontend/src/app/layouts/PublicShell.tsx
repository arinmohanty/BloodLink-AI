import { Link, NavLink, Outlet } from "react-router-dom";
import { Droplets, Siren } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ThemeToggle } from "@/components/shared/ThemeToggle";

const NAV = [
  { to: "/how-it-works", label: "How it works" },
  { to: "/compatibility", label: "Compatibility" },
  { to: "/eligibility", label: "Eligibility" },
  { to: "/faq", label: "FAQ" },
];

export function PublicShell() {
  return (
    <div className="flex min-h-screen flex-col">
      <header className="sticky top-0 z-40 border-b bg-background/95 backdrop-blur">
        <div className="container flex h-16 items-center justify-between gap-4">
          <Link to="/" className="flex items-center gap-2 font-semibold">
            <Droplets className="size-6 text-primary" /> BloodLink AI
          </Link>
          <nav className="hidden items-center gap-6 md:flex">
            {NAV.map((n) => (
              <NavLink
                key={n.to}
                to={n.to}
                className={({ isActive }) =>
                  `text-sm transition-colors hover:text-foreground ${isActive ? "text-foreground font-medium" : "text-muted-foreground"}`
                }
              >
                {n.label}
              </NavLink>
            ))}
          </nav>
          <div className="flex items-center gap-2">
            <ThemeToggle />
            <Button asChild variant="ghost" size="sm" className="hidden sm:inline-flex">
              <Link to="/login">Login</Link>
            </Button>
            <Button asChild size="sm">
              <Link to="/register">Sign up</Link>
            </Button>
            <Button asChild variant="destructive" size="sm">
              <Link to="/emergency-request">
                <Siren className="size-4" /> Emergency
              </Link>
            </Button>
          </div>
        </div>
      </header>

      <main className="flex-1">
        <Outlet />
      </main>

      <footer className="border-t bg-muted/30">
        <div className="container grid gap-8 py-10 md:grid-cols-4">
          <div className="space-y-2">
            <div className="flex items-center gap-2 font-semibold">
              <Droplets className="size-5 text-primary" /> BloodLink AI
            </div>
            <p className="text-sm text-muted-foreground">
              Intelligent blood management, emergency response & analytics.
            </p>
          </div>
          <FooterCol title="Platform" links={[["How it works", "/how-it-works"], ["Compatibility", "/compatibility"], ["Eligibility", "/eligibility"]]} />
          <FooterCol title="Company" links={[["About", "/about"], ["Services", "/services"], ["Contact", "/contact"]]} />
          <FooterCol title="Help" links={[["FAQ", "/faq"], ["Blog", "/blog"], ["Emergency request", "/emergency-request"]]} />
        </div>
        <div className="border-t py-4 text-center text-xs text-muted-foreground">
          © {new Date().getFullYear()} BloodLink AI · MCA Major Project
        </div>
      </footer>
    </div>
  );
}

function FooterCol({ title, links }: { title: string; links: [string, string][] }) {
  return (
    <div className="space-y-2">
      <p className="text-sm font-medium">{title}</p>
      <ul className="space-y-1.5">
        {links.map(([label, to]) => (
          <li key={to}>
            <Link to={to} className="text-sm text-muted-foreground hover:text-foreground">
              {label}
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
