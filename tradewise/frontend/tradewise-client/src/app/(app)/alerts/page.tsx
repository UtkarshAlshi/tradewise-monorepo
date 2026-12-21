"use client";

import { useMemo } from "react";
import Link from "next/link";
import { PageContainer } from "@/components/common/page-container";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { EmptyState } from "@/components/common/empty-state";
import { CreateMonitorForm } from "@/components/alerts/create-monitor-form";
import { MonitorList } from "@/components/alerts/monitor-list";
import { NotificationBody } from "@/components/notifications/notification-body";
import { useMonitors, useNotificationActions, useNotificationsList } from "@/hooks/use-notifications";
import { useStrategies } from "@/hooks/use-strategies";
import { useLivePrices } from "@/hooks/use-live-prices";
import { toErrorMessage } from "@/lib/utils/errors";
import { formatDateTime } from "@/lib/utils/format";

export default function AlertsPage() {
  const strategies = useStrategies();
  const monitors = useMonitors();
  const notifications = useNotificationsList();
  const { markAllRead } = useNotificationActions();

  const symbols = useMemo(() => monitors.data?.map((monitor) => monitor.symbol) ?? [], [monitors.data]);
  const { prices } = useLivePrices(symbols);

  return (
    <PageContainer className="space-y-6">
      <div>
        <h1 className="page-title">Live alerts</h1>
        <p className="page-subtitle">
          Run a saved strategy against the live price stream and get notified the moment its BUY or SELL rules trigger.
        </p>
      </div>

      <div className="panel space-y-4 p-5">
        <div>
          <p className="text-lg font-semibold text-slate-100">New monitor</p>
          <p className="text-sm text-muted">
            Indicators are computed from live one-minute bars, so a monitor needs some warm-up time (e.g. an SMA(20) needs
            20 minutes of trades) before it can signal. Alerts fire when a rule changes from false to true.
          </p>
        </div>
        {strategies.isLoading ? <p className="text-sm text-muted">Loading strategies…</p> : null}
        {strategies.isError ? <p className="text-sm text-red-300">{toErrorMessage(strategies.error)}</p> : null}
        {strategies.data && strategies.data.length === 0 ? (
          <p className="text-sm text-muted">
            You need a strategy first. <Link href="/strategies/new" className="text-brand">Create one</Link>.
          </p>
        ) : null}
        {strategies.data && strategies.data.length > 0 ? <CreateMonitorForm strategies={strategies.data} /> : null}
      </div>

      <section className="space-y-3">
        <h2 className="text-lg font-semibold text-slate-100">Monitors</h2>
        {monitors.isLoading ? <LoadingState label="Loading monitors..." /> : null}
        {monitors.isError ? <ErrorState message={toErrorMessage(monitors.error)} /> : null}
        {monitors.data && monitors.data.length === 0 ? (
          <EmptyState title="No monitors yet" description="Start one above to receive live BUY/SELL alerts." />
        ) : null}
        {monitors.data && monitors.data.length > 0 ? <MonitorList monitors={monitors.data} prices={prices} /> : null}
      </section>

      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold text-slate-100">Recent alerts</h2>
          {notifications.data?.some((item) => !item.read) ? (
            <button type="button" className="secondary-btn" disabled={markAllRead.isPending} onClick={() => markAllRead.mutate()}>
              Mark all read
            </button>
          ) : null}
        </div>
        {notifications.isLoading ? <LoadingState label="Loading alerts..." /> : null}
        {notifications.isError ? <ErrorState message={toErrorMessage(notifications.error)} /> : null}
        {notifications.data && notifications.data.length === 0 ? (
          <EmptyState title="No alerts yet" description="Signals from your monitors will be listed here." />
        ) : null}
        {notifications.data && notifications.data.length > 0 ? (
          <div className="panel divide-y divide-border">
            {notifications.data.map((item) => (
              <div key={item.id} className="flex items-start gap-3 p-4">
                <span className={`mt-1.5 inline-flex h-2.5 w-2.5 shrink-0 rounded-full ${item.read ? "bg-slate-600" : "bg-brand"}`} />
                <div className="flex-1"><NotificationBody item={item} /></div>
                <span className="shrink-0 text-xs text-muted">{formatDateTime(item.createdAt)}</span>
              </div>
            ))}
          </div>
        ) : null}
      </section>
    </PageContainer>
  );
}
