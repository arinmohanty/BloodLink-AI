import { useTheme } from "@/app/providers/ThemeProvider";
import { PageHeader } from "@/components/shared/PageHeader";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { cn } from "@/lib/utils";
import { Monitor, Sun, Moon } from "lucide-react";

export function Settings() {
  const { theme, setTheme } = useTheme();
  const options = [
    { value: "system", label: "System", icon: Monitor },
    { value: "light", label: "Light", icon: Sun },
    { value: "dark", label: "Dark", icon: Moon },
  ] as const;

  return (
    <div className="max-w-2xl">
      <PageHeader title="Settings" description="Appearance and preferences." />
      <Card>
        <CardHeader><CardTitle>Appearance</CardTitle></CardHeader>
        <CardContent>
          <div className="grid grid-cols-3 gap-3">
            {options.map(({ value, label, icon: Icon }) => (
              <button key={value} onClick={() => setTheme(value)} aria-pressed={theme === value}
                className={cn("flex flex-col items-center gap-2 rounded-md border p-4 transition-colors",
                  theme === value ? "border-primary bg-primary/5" : "hover:bg-muted")}>
                <Icon className="size-6" />
                <span className="text-sm">{label}</span>
              </button>
            ))}
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
