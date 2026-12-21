"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { BarChart3, BellRing, BriefcaseBusiness, LayoutDashboard, LineChart, Trophy, X } from "lucide-react";
import { cn } from "@/lib/utils/cn";
import { useUiStore } from "@/store/ui-store";

const items = [
  { href: "/dashboard", label: "Dashboard", icon: LayoutDashboard },
  { href: "/portfolios", label: "Portfolios", icon: BriefcaseBusiness },
  { href: "/strategies", label: "Strategies", icon: LineChart },
  { href: "/backtest", label: "Backtest", icon: BarChart3 },
  { href: "/alerts", label: "Live alerts", icon: BellRing },
  { href: "/leaderboard", label: "Leaderboard", icon: Trophy },
];

function NavLinks({ onNavigate }: { onNavigate?: () => void }) {
  const pathname = usePathname();
  return (
    <nav className="space-y-2">
      {items.map((item) => {
        const Icon = item.icon;
        const active = pathname === item.href || pathname.startsWith(`${item.href}/`);
        return (
          <Link
            key={item.href}
            href={item.href}
            onClick={onNavigate}
            aria-current={active ? "page" : undefined}
            className={cn(
              "flex items-center gap-3 rounded-xl px-4 py-3 text-sm transition",
              active ? "bg-brand text-white" : "text-slate-300 hover:bg-slate-800/70 hover:text-white",
            )}
          >
            <Icon className="h-4 w-4" />
            <span>{item.label}</span>
          </Link>
        );
      })}
    </nav>
  );
}

function Brand() {
  return (
    <div className="mb-8 flex items-center gap-3">
      <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand font-semibold text-white">T</div>
      <div>
        <p className="text-base font-semibold text-slate-100">TradeWise</p>
        <p className="text-xs text-muted">Strategy & portfolio console</p>
      </div>
    </div>
  );
}

export function AppSidebar() {
  const mobileOpen = useUiStore((state) => state.mobileNavOpen);
  const setMobileOpen = useUiStore((state) => state.setMobileNavOpen);

  return (
    <>
      <aside className="hidden w-72 shrink-0 border-r border-border bg-panelAlt lg:block">
        <div className="sticky top-0 p-6">
          <Brand />
          <NavLinks />
        </div>
      </aside>

      {mobileOpen ? (
        <div className="fixed inset-0 z-50 flex bg-black/50 lg:hidden" onClick={() => setMobileOpen(false)}>
          <aside className="h-full w-72 border-r border-border bg-panelAlt p-6" onClick={(event) => event.stopPropagation()}>
            <div className="flex items-start justify-between">
              <Brand />
              <button type="button" className="secondary-btn px-3" aria-label="Close menu" onClick={() => setMobileOpen(false)}>
                <X className="h-4 w-4" />
              </button>
            </div>
            <NavLinks onNavigate={() => setMobileOpen(false)} />
          </aside>
        </div>
      ) : null}
    </>
  );
}
