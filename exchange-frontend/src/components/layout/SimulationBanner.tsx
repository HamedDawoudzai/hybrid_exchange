/**
 * Persistent notice that the application is a simulation.
 * Shown on every page so it is never mistaken for a real brokerage.
 */
export function SimulationBanner() {
  return (
    <div
      role="note"
      aria-label="Simulation notice"
      className="w-full bg-gold-500/10 border-b border-gold-600/30 text-center text-[11px] tracking-wide text-gold-500 px-4 py-1.5"
    >
      <span className="font-semibold uppercase tracking-[0.2em]">Simulated exchange</span>
      <span className="mx-2 text-gold-600/60">|</span>
      Fictional instruments, synthetic prices and virtual currency. No real money, accounts or trades.
    </div>
  );
}
