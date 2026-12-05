import { BUYER_FEE_RATE } from "./hashrate-lab.mjs";

// Rates and results are USD. The caller controls currency conversion and display.
export function compareMiningStrategy({
  hours, grossPerDay, watts, peakHours, peakRate, offPeakRate,
  rentalPerDay, setupFee, poolFeePercent, payoutThreshold, spendingCap,
}) {
  const inputs = [
    hours, grossPerDay, watts, peakHours, peakRate, offPeakRate,
    rentalPerDay, setupFee, poolFeePercent, payoutThreshold, spendingCap,
  ];
  if (!inputs.every((value) => Number.isFinite(value) && value >= 0) ||
      hours <= 0 || hours > 240 || peakHours > 24 || poolFeePercent > 100) return null;

  const days = hours / 24;
  const gross = grossPerDay * days;
  const poolFee = gross * poolFeePercent / 100;
  const power = (watts / 1000) * (peakHours * peakRate + (24 - peakHours) * offPeakRate) * days;
  const rental = rentalPerDay * days * (1 + BUYER_FEE_RATE) + setupFee;
  const physicalNet = gross - poolFee - power;
  const rentalNet = gross - poolFee - rental;
  const dailyPoolCredit = grossPerDay * (1 - poolFeePercent / 100);
  const payoutDays = dailyPoolCredit > 0 ? payoutThreshold / dailyPoolCredit : null;
  if (![gross, poolFee, power, rental, physicalNet, rentalNet, dailyPoolCredit].every(Number.isFinite) ||
      (payoutDays !== null && !Number.isFinite(payoutDays))) return null;

  return { gross, poolFee, power, rental, physicalNet, rentalNet, payoutDays, withinCap: rental <= spendingCap };
}

export function snapshotStatus(quotedAtMs, nowMs, maxAgeMs = 5 * 60 * 1000) {
  if (!Number.isFinite(quotedAtMs) || quotedAtMs <= 0 || quotedAtMs > nowMs) return "Unavailable";
  return nowMs - quotedAtMs > maxAgeMs ? "Stale" : "Recent";
}
