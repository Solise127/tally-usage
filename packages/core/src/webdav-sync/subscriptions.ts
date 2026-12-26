import { SUBSCRIPTION_CHANNELS, type SubscriptionChannelId } from '../subscription/shared/subscription-channels.js';
import { readSubscription } from '../subscription/read.js';
import type {
  WebDavSubscriptionBundle,
  WebDavSubscriptionChannel,
  WebDavSubscriptionSummaryRow,
  WebDavSubscriptionWindow,
} from './types.js';

interface RawRateWindow {
  id?: unknown;
  label?: unknown;
  usedPercent?: unknown;
  remainingPercent?: unknown;
  resetsAt?: unknown;
  expiresAt?: unknown;
}

interface RawAmounts {
  used?: unknown;
  total?: unknown;
  remaining?: unknown;
  unit?: unknown;
}

interface RawLimitItem {
  id?: unknown;
  label?: unknown;
  modelName?: unknown;
  usedPercent?: unknown;
  remainingPercent?: unknown;
  exhausted?: unknown;
  unlimited?: unknown;
  resetsAt?: unknown;
  expiresAt?: unknown;
  remaining?: unknown;
  total?: unknown;
  description?: unknown;
  amounts?: RawAmounts;
  // DeepSeek currency balance fields
  granted?: unknown;
  toppedUp?: unknown;
  currency?: unknown;
}

function clampPct(value: unknown): number | null {
  if (typeof value !== 'number' || !Number.isFinite(value)) return null;
  return Math.max(0, Math.min(100, Math.round(value * 10) / 10));
}

function nonNegNum(value: unknown): number | null {
  if (typeof value !== 'number' || !Number.isFinite(value) || value < 0) return null;
  return value;
}

function toTimestamp(value: unknown): number | null {
  if (typeof value !== 'number' || !Number.isFinite(value) || value <= 0) return null;
  return value > 10_000_000_000 ? Math.floor(value / 1_000) : Math.round(value);
}

function formatNum(value: number, maxFractionDigits = 2): string {
  return value.toLocaleString('zh-CN', { maximumFractionDigits: maxFractionDigits });
}

function currencySymbol(currency: unknown): string {
  if (typeof currency === 'string' && currency.trim().toUpperCase() === 'USD') return '$';
  return '¥';
}

function extractNamedWindow(
  raw: unknown,
  id: string,
  label: string,
): WebDavSubscriptionWindow | null {
  if (!raw || typeof raw !== 'object') return null;
  const w = raw as RawRateWindow;
  const used = clampPct(w.usedPercent);
  const rem = clampPct(w.remainingPercent);
  const pct = used ?? (rem !== null ? clampPct(100 - rem) : null);
  if (pct === null) return null;
  const expiresAt = toTimestamp(w.expiresAt);
  const resetsAt = expiresAt ?? toTimestamp(w.resetsAt);
  return {
    id,
    label: typeof w.label === 'string' && w.label.trim() ? w.label.trim() : label,
    usedPercent: pct,
    resetsAt,
    ...(expiresAt ? { resetDisplay: 'days-only' as const } : {}),
  };
}

/**
 * Convert any desktop subscription snapshot (namedWindow / modelPool / limitCollection /
 * DeepSeek currency balance / multi-account array like Kimi) into sanitized WebDAV channel entries.
 * Never exports cookies, tokens, emails, or credentials.
 */
export function normalizeSubscriptionSnapshot(
  channelId: string,
  channelLabel: string,
  raw: unknown,
  nowSec = Math.floor(Date.now() / 1000),
): WebDavSubscriptionChannel[] {
  if (!raw) return [];
  if (Array.isArray(raw)) {
    const readyItems = raw.filter(
      (item) => item && typeof item === 'object' && (item as Record<string, unknown>).status === 'ready',
    );
    const out: WebDavSubscriptionChannel[] = [];
    readyItems.forEach((item, idx) => {
      const suffix = readyItems.length > 1 ? ` #${idx + 1}` : '';
      const id = readyItems.length > 1 ? `${channelId}-${idx + 1}` : channelId;
      out.push(...normalizeSubscriptionSnapshot(id, `${channelLabel}${suffix}`, item, nowSec));
    });
    return out;
  }
  if (typeof raw !== 'object') return [];

  const obj = raw as Record<string, unknown>;
  if (obj.status !== 'ready') return [];

  const baseId = channelId.toLowerCase();
  let resolvedLabel = channelLabel;
  if (baseId === 'minimax' && obj.region === 'mainland') {
    resolvedLabel = 'MiniMax CN';
  } else if (baseId === 'zcode' && obj.provider === 'bigmodel') {
    resolvedLabel = 'ZCode CN';
  }

  const planLabel =
    typeof obj.planLabel === 'string' && obj.planLabel.trim()
      ? obj.planLabel.trim()
      : null;
  const fetchedAt = toTimestamp(obj.fetchedAt) ?? nowSec;
  const windows: WebDavSubscriptionWindow[] = [];
  const summaryRows: WebDavSubscriptionSummaryRow[] = [];

  // 1. Named windows (Claude, Codex, Grok Bot)
  const fiveHour = extractNamedWindow(obj.fiveHour, 'fiveHour', '5h');
  if (fiveHour) windows.push(fiveHour);
  const weeklyRaw = obj.weekly && typeof obj.weekly === 'object' ? (obj.weekly as RawRateWindow) : null;
  const weeklyLabel = weeklyRaw?.expiresAt ? '试用' : '7d';
  const weekly = extractNamedWindow(obj.weekly, 'weekly', weeklyLabel);
  if (weekly) windows.push(weekly);
  const sevenDay = extractNamedWindow(obj.sevenDay, 'sevenDay', '7d');
  if (sevenDay) windows.push(sevenDay);
  const monthly = extractNamedWindow(obj.monthly, 'monthly', '月度');
  if (monthly) windows.push(monthly);

  if (Array.isArray(obj.extraWindows)) {
    for (const [idx, ew] of obj.extraWindows.entries()) {
      const win = extractNamedWindow(ew, `extra-${idx}`, `附加窗口 ${idx + 1}`);
      if (win) windows.push(win);
    }
  }

  // Codex credits balance (if present)
  if (obj.credits && typeof obj.credits === 'object') {
    const credits = obj.credits as Record<string, unknown>;
    if (credits.unlimited === true) {
      summaryRows.push({ label: '额外额度', value: '无限' });
    } else if (typeof credits.balance === 'string' && credits.balance.trim()) {
      summaryRows.push({ label: '额外额度', value: credits.balance.trim() });
    } else if (typeof credits.balance === 'number' && Number.isFinite(credits.balance)) {
      summaryRows.push({ label: '额外额度', value: `$${credits.balance.toFixed(2)}` });
    }
  }

  // 2. Cursor & model-pool snapshots (plan / cursorModels / primaryModels / otherModels / grokBot)
  const plan = extractNamedWindow(obj.plan, 'plan', 'Plan');
  if (plan) {
    windows.push(plan);
  } else {
    const cursorModels = extractNamedWindow(obj.cursorModels, 'cursorModels', 'Auto');
    if (cursorModels) windows.push(cursorModels);
    const primary = extractNamedWindow(obj.primaryModels, 'primaryModels', '主力模型');
    if (primary) windows.push(primary);
    const other = extractNamedWindow(obj.otherModels, 'otherModels', 'API');
    if (other) windows.push(other);
  }
  const grokBot = extractNamedWindow(obj.grokBot, 'grokBot', 'Grok Bot');
  if (grokBot) windows.push(grokBot);

  // 3. Limit collections (DeepSeek balances, Antigravity, Trae, Qoder, Copilot, MiniMax, Kimi, ZCode, OpenCode, Grok)
  const rawLimits =
    Array.isArray(obj.modelLimits) && obj.modelLimits.length > 0
      ? obj.modelLimits
      : Array.isArray(obj.limits)
        ? obj.limits
        : [];

  for (const entry of rawLimits) {
    if (!entry || typeof entry !== 'object') continue;
    const item = entry as RawLimitItem;

    // 3a. DeepSeek currency balance entries (granted / toppedUp without usedPercent)
    const granted = nonNegNum(item.granted);
    const toppedUp = nonNegNum(item.toppedUp);
    if (granted !== null || toppedUp !== null) {
      const sym = currencySymbol(item.currency);
      if (granted !== null) {
        summaryRows.push({ label: '赠送余额', value: `${sym}${granted.toFixed(2)}` });
      }
      if (toppedUp !== null) {
        summaryRows.push({ label: '充值余额', value: `${sym}${toppedUp.toFixed(2)}` });
      }
      continue;
    }

    // MiniMax video 5h filter parity with dashboard
    if (baseId === 'minimax' && item.modelName === 'video' && item.id === 'five-hour') {
      continue;
    }

    // ZCode skips MCP in main quota bars on Windows
    if (baseId === 'zcode' && item.id === 'mcp') {
      continue;
    }

    const id = typeof item.id === 'string' && item.id.trim() ? item.id.trim() : `limit-${windows.length}`;
    let label = typeof item.label === 'string' && item.label.trim() ? item.label.trim() : id;
    if (baseId === 'qoder') {
      if (id === 'plan') label = 'Credits';
      else if (id === 'add-on') label = 'Add-on';
    } else if (baseId === 'minimax' && typeof item.modelName === 'string' && item.modelName && item.modelName !== 'general') {
      if (item.modelName !== 'image' && item.modelName !== 'video') {
        label = `${item.modelName} · ${label}`;
      }
    }

    const amounts = item.amounts && typeof item.amounts === 'object' ? item.amounts : null;
    const amtTotal = nonNegNum(amounts?.total);
    const amtUsed = nonNegNum(amounts?.used);
    const amtRemaining =
      nonNegNum(amounts?.remaining) ??
      (amtTotal !== null && amtUsed !== null ? Math.max(0, amtTotal - amtUsed) : null);
    const amtUnit = typeof amounts?.unit === 'string' ? amounts.unit : null;

    let pct: number | null = null;
    let valueText: string | null = null;
    let hideProgress = false;

    if (item.exhausted === true) {
      pct = 100;
      valueText = '已用尽';
    } else if (item.unlimited === true) {
      pct = 0;
      valueText = baseId.startsWith('trae') ? '不限量' : '无限';
      hideProgress = baseId.startsWith('trae');
    } else {
      const remPct = clampPct(item.remainingPercent);
      const usedPct = clampPct(item.usedPercent);
      if (remPct !== null) {
        pct = clampPct(100 - remPct);
      } else if (baseId === 'qoder' && amtTotal !== null && amtRemaining !== null) {
        pct = amtTotal === 0 ? 100 : clampPct(100 - (amtRemaining / amtTotal) * 100);
      } else if (usedPct !== null) {
        pct = usedPct;
      } else if (amtTotal !== null && amtTotal > 0 && amtUsed !== null) {
        pct = clampPct((amtUsed / amtTotal) * 100);
      }
    }

    if (pct === null) continue;

    if (!valueText && baseId === 'trae-cn' && amtTotal !== null && amtUsed !== null) {
      const rem = Math.max(0, amtTotal - amtUsed);
      valueText = `${formatNum(rem)} / ${formatNum(amtTotal)} 积分`;
      if (amtTotal === 0) hideProgress = true;
    } else if (!valueText && baseId === 'trae-global' && amtTotal !== null && amtUsed !== null) {
      const rem = Math.max(0, amtTotal - amtUsed);
      valueText = `$${rem.toFixed(2)} / $${amtTotal.toFixed(2)}`;
    }

    let detail: string | null = null;
    if (typeof item.remaining === 'number' && typeof item.total === 'number' && item.total > 0) {
      detail = `剩余 ${Math.round(item.remaining)} / ${Math.round(item.total)}`;
    } else if (amtRemaining !== null && amtTotal !== null && amtTotal > 0 && !valueText) {
      const unitSuffix = amtUnit === 'credits' ? ' 积分' : amtUnit === 'usd' ? ' USD' : '';
      detail = `剩余 ${formatNum(amtRemaining)} / ${formatNum(amtTotal)}${unitSuffix}`;
    } else if (typeof item.description === 'string' && item.description.trim()) {
      detail = item.description.trim().slice(0, 60);
    }

    const expiresAt = toTimestamp(item.expiresAt);
    const resetsAt = expiresAt ?? toTimestamp(item.resetsAt);
    const resetDisplay =
      expiresAt || baseId === 'qoder' ? ('days-only' as const) : undefined;

    windows.push({
      id,
      label,
      usedPercent: pct,
      resetsAt,
      ...(detail ? { detail } : {}),
      ...(valueText ? { valueText } : {}),
      ...(hideProgress ? { hideProgress } : {}),
      ...(resetDisplay ? { resetDisplay } : {}),
    });
  }

  if (windows.length === 0 && summaryRows.length === 0) return [];
  return [
    {
      channelId,
      label: resolvedLabel,
      planLabel,
      fetchedAt,
      windows,
      ...(summaryRows.length > 0 ? { summaryRows } : {}),
    },
  ];
}

function withTimeout<T>(promise: Promise<T>, ms: number): Promise<T> {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('subscription read timeout')), ms);
    timer.unref?.();
    promise.then(
      (v) => {
        clearTimeout(timer);
        resolve(v);
      },
      (err) => {
        clearTimeout(timer);
        reject(err);
      },
    );
  });
}

/**
 * Collect sanitized subscription quota snapshots from all configured local channels.
 */
export async function collectLocalSubscriptionBundle(
  deviceId: string,
  deviceName: string,
  reader: (channel: SubscriptionChannelId) => Promise<unknown> = (ch) =>
    readSubscription(ch, { forceRefresh: false }),
): Promise<WebDavSubscriptionBundle> {
  const nowIso = new Date().toISOString();
  const nowSec = Math.floor(Date.now() / 1000);

  const settled = await Promise.allSettled(
    SUBSCRIPTION_CHANNELS.map(async (ch) => {
      const raw = await withTimeout(reader(ch.id), 6_000);
      return normalizeSubscriptionSnapshot(ch.id, ch.label, raw, nowSec);
    }),
  );

  const channels: WebDavSubscriptionChannel[] = [];
  for (const res of settled) {
    if (res.status === 'fulfilled') {
      channels.push(...res.value);
    }
  }

  return {
    schemaVersion: 1,
    deviceId,
    deviceName,
    updatedAt: nowIso,
    channels,
  };
}
