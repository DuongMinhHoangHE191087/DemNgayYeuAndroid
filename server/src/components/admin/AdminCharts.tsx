'use client';

import type { CountryMetric, DailyMetricPoint } from './adminTypes';

export function RevenueAndUsersChart({ series }: { series: DailyMetricPoint[] }) {
  const recent = series.slice(-14);
  const maxRev = Math.max(1, ...recent.map((d) => d.iapRevenueUsd + d.adsRevenueUsd));
  const maxUsers = Math.max(1, ...recent.map((d) => d.newUsers));

  return (
    <div className="rounded-2xl border border-pink-200 bg-white p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h3 className="text-sm font-bold text-[#1F0416]">Doanh thu &amp; Tăng trưởng User (14 ngày gần nhất)</h3>
          <p className="text-xs text-[#4A1934]">Cột hồng đậm: IAP · Cột hồng nhạt: Quảng cáo · Đường chấm: User mới</p>
        </div>
        <div className="flex gap-3 text-[11px] font-medium text-[#4A1934]">
          <span className="flex items-center gap-1"><i className="inline-block h-2.5 w-2.5 rounded-sm bg-[#C2185B]" /> IAP</span>
          <span className="flex items-center gap-1"><i className="inline-block h-2.5 w-2.5 rounded-sm bg-[#F48FB1]" /> Ads</span>
          <span className="flex items-center gap-1"><i className="inline-block h-2.5 w-2.5 rounded-full bg-[#4A1934]" /> User mới</span>
        </div>
      </div>

      <div className="mt-4 overflow-x-auto">
        <svg viewBox="0 0 640 190" className="h-48 w-full min-w-[480px]">
          {[0, 0.5, 1].map((ratio) => {
            const y = 150 - ratio * 120;
            return (
              <line
                key={ratio}
                x1={24}
                x2={624}
                y1={y}
                y2={y}
                stroke="#FCE4EC"
                strokeWidth={1}
              />
            );
          })}

          {recent.map((point, idx) => {
            const slotW = 600 / Math.max(1, recent.length);
            const x = 28 + idx * slotW;
            const barW = Math.min(24, slotW * 0.62);
            const iapH = (point.iapRevenueUsd / maxRev) * 115;
            const adsH = (point.adsRevenueUsd / maxRev) * 115;
            const iapY = 150 - iapH;
            const adsY = iapY - adsH;

            return (
              <g key={point.date}>
                <title>
                  {`${point.date}: IAP $${point.iapRevenueUsd.toFixed(2)} | Ads $${point.adsRevenueUsd.toFixed(2)} | +${point.newUsers} users`}
                </title>
                <rect x={x} y={adsY} width={barW} height={Math.max(0, adsH)} rx={3} fill="#F48FB1" />
                <rect x={x} y={iapY} width={barW} height={Math.max(0, iapH)} rx={3} fill="#C2185B" />
                <text
                  x={x + barW / 2}
                  y={172}
                  textAnchor="middle"
                  className="fill-[#4A1934] text-[9px]"
                >
                  {point.date.slice(5)}
                </text>
              </g>
            );
          })}

          {recent.length > 1 && (
            <polyline
              fill="none"
              stroke="#4A1934"
              strokeWidth={2}
              points={recent
                .map((p, idx) => {
                  const slotW = 600 / recent.length;
                  const cx = 28 + idx * slotW + Math.min(24, slotW * 0.62) / 2;
                  const cy = 150 - (p.newUsers / maxUsers) * 110;
                  return `${cx},${cy}`;
                })
                .join(' ')}
            />
          )}
          {recent.map((p, idx) => {
            const slotW = 600 / Math.max(1, recent.length);
            const cx = 28 + idx * slotW + Math.min(24, slotW * 0.62) / 2;
            const cy = 150 - (p.newUsers / maxUsers) * 110;
            return <circle key={`dot-${p.date}`} cx={cx} cy={cy} r={3} fill="#4A1934" />;
          })}
        </svg>
      </div>
    </div>
  );
}

export function CountryShareBars({ countries }: { countries: CountryMetric[] }) {
  const top = countries.slice(0, 6);
  const maxUsers = Math.max(1, ...top.map((c) => c.users));

  return (
    <div className="rounded-2xl border border-pink-200 bg-white p-5">
      <h3 className="text-sm font-bold text-[#1F0416]">Phân bố Người dùng theo Quốc gia</h3>
      <p className="text-xs text-[#4A1934]">Top thị trường đang hoạt động &amp; doanh thu quy đổi USD</p>
      <div className="mt-4 space-y-3">
        {top.length === 0 ? (
          <p className="text-xs text-[#4A1934]">Chưa có dữ liệu quốc gia.</p>
        ) : (
          top.map((c) => (
            <div key={c.countryCode} className="space-y-1 text-xs">
              <div className="flex items-center justify-between">
                <span className="font-semibold text-[#1F0416]">
                  {c.countryCode} <span className="font-normal text-[#4A1934]">({c.users} users · {c.sharePct}%)</span>
                </span>
                <span className="font-semibold text-[#C2185B]">${c.totalRevenueUsd.toFixed(2)}</span>
              </div>
              <div className="h-2.5 w-full overflow-hidden rounded-full bg-pink-100">
                <div
                  className="h-full rounded-full bg-[#C2185B]"
                  style={{ width: `${Math.max(4, (c.users / maxUsers) * 100)}%` }}
                />
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
