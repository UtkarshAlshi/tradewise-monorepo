"use client";

import { useMemo, useState } from "react";

export type LineSeries = {
  label: string;
  color: string;
  values: number[];
  dashed?: boolean;
};

type Props = {
  labels: string[];
  series: LineSeries[];
  height?: number;
  formatValue?: (value: number) => string;
  ariaLabel: string;
};

const WIDTH = 800;
const PAD = { top: 12, right: 12, bottom: 24, left: 12 };

/** Dependency-free responsive SVG line chart with a hover crosshair. */
export function LineChart({ labels, series, height = 260, formatValue = (v) => v.toFixed(2), ariaLabel }: Props) {
  const [hover, setHover] = useState<number | null>(null);
  const count = labels.length;

  const { min, max } = useMemo(() => {
    const all = series.flatMap((s) => s.values).filter((v) => Number.isFinite(v));
    if (all.length === 0) return { min: 0, max: 1 };
    const lo = Math.min(...all);
    const hi = Math.max(...all);
    const pad = (hi - lo) * 0.08 || Math.abs(hi) * 0.05 || 1;
    return { min: lo - pad, max: hi + pad };
  }, [series]);

  if (count === 0) return null;

  const innerW = WIDTH - PAD.left - PAD.right;
  const innerH = height - PAD.top - PAD.bottom;
  const x = (i: number) => PAD.left + (count === 1 ? innerW / 2 : (i / (count - 1)) * innerW);
  const y = (v: number) => PAD.top + innerH - ((v - min) / (max - min)) * innerH;

  const path = (values: number[]) =>
    values.map((v, i) => `${i === 0 ? "M" : "L"}${x(i).toFixed(1)},${y(v).toFixed(1)}`).join(" ");

  const tickIdx = count <= 1 ? [0] : [0, Math.floor((count - 1) / 2), count - 1];

  function onMove(event: React.MouseEvent<SVGSVGElement>) {
    const rect = event.currentTarget.getBoundingClientRect();
    const ratio = (event.clientX - rect.left) / rect.width;
    const svgX = ratio * WIDTH;
    const idx = Math.round(((svgX - PAD.left) / innerW) * (count - 1));
    setHover(Math.max(0, Math.min(count - 1, idx)));
  }

  return (
    <div className="relative">
      <div className="mb-3 flex flex-wrap gap-4 text-xs text-muted">
        {series.map((s) => (
          <span key={s.label} className="inline-flex items-center gap-2">
            <span className="inline-block h-0.5 w-4" style={{ background: s.color }} />
            {s.label}
          </span>
        ))}
      </div>
      <svg
        viewBox={`0 0 ${WIDTH} ${height}`}
        className="h-auto w-full"
        role="img"
        aria-label={ariaLabel}
        onMouseMove={onMove}
        onMouseLeave={() => setHover(null)}
      >
        {[0.25, 0.5, 0.75].map((f) => (
          <line key={f} x1={PAD.left} x2={WIDTH - PAD.right} y1={PAD.top + innerH * f} y2={PAD.top + innerH * f} stroke="#1E293B" />
        ))}
        {series.map((s) => (
          <path
            key={s.label}
            d={path(s.values)}
            fill="none"
            stroke={s.color}
            strokeWidth={2}
            strokeDasharray={s.dashed ? "6 4" : undefined}
            strokeLinejoin="round"
          />
        ))}
        {tickIdx.map((i) => (
          <text
            key={i}
            x={x(i)}
            y={height - 6}
            fill="#94A3B8"
            fontSize={11}
            textAnchor={i === 0 ? "start" : i === count - 1 ? "end" : "middle"}
          >
            {labels[i]}
          </text>
        ))}
        {hover !== null ? (
          <g>
            <line x1={x(hover)} x2={x(hover)} y1={PAD.top} y2={PAD.top + innerH} stroke="#475569" strokeDasharray="3 3" />
            {series.map((s) =>
              Number.isFinite(s.values[hover]) ? (
                <circle key={s.label} cx={x(hover)} cy={y(s.values[hover])} r={4} fill={s.color} />
              ) : null,
            )}
          </g>
        ) : null}
      </svg>
      {hover !== null ? (
        <div className="pointer-events-none absolute right-2 top-8 rounded-lg border border-border bg-slate-950/90 px-3 py-2 text-xs">
          <p className="mb-1 text-muted">{labels[hover]}</p>
          {series.map((s) => (
            <p key={s.label} style={{ color: s.color }}>
              {s.label}: {formatValue(s.values[hover])}
            </p>
          ))}
        </div>
      ) : null}
    </div>
  );
}
