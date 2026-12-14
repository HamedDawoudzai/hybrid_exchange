"use client";

import { useWatchlist } from "@/hooks/useWatchlist";
import { formatCurrency } from "@/lib/utils";
import Link from "next/link";
import { toast } from "sonner";

export function WatchlistPanel() {
  const { watchlist, isLoading, removeFromWatchlist, isRemoving } = useWatchlist();

  const handleRemove = async (symbol: string, e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    try {
      await removeFromWatchlist(symbol);
      toast.success(`Removed ${symbol} from watchlist`);
    } catch (err: unknown) {
      const message = (err as { response?: { data?: { message?: string } } }).response?.data?.message;
      toast.error(message || "Failed to remove from watchlist");
    }
  };

  if (isLoading) {
    return (
      <div className="space-y-3">
        {[1, 2, 3].map((i) => (
          <div key={i} className="h-16 rounded-lg bg-neutral-800/50 animate-pulse" />
        ))}
      </div>
    );
  }

  if (watchlist.length === 0) {
    return (
      <div className="text-center py-8">
        <div className="w-12 h-12 mx-auto mb-3 rounded-full bg-neutral-800/50 flex items-center justify-center">
          <svg className="w-6 h-6 text-neutral-500" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <g strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5}><polygon points="12.00,3.20 14.29,9.24 20.75,9.56 15.71,13.61 17.41,19.84 12.00,16.30 6.59,19.84 8.29,13.61 3.25,9.56 9.71,9.24" /></g>
          </svg>
        </div>
        <p className="text-sm text-neutral-500">No items in watchlist</p>
        <p className="text-xs text-neutral-600 mt-1">Star assets on trade pages to add them</p>
      </div>
    );
  }

  return (
    <div className="space-y-2">
      {watchlist.map((item) => {
        const priceChange = item.priceChangePercent24h ?? 0;
        const isPositive = priceChange >= 0;
        const changeColor = isPositive ? "text-success-500" : "text-danger-500";
        const changeBg = isPositive ? "bg-success-500/10" : "bg-danger-500/10";

        return (
          <Link key={item.id} href={`/trade/${item.symbol}`}>
            <div className="group flex items-center justify-between p-3 rounded-lg border border-neutral-800/50 bg-neutral-900/30 hover:border-gold-600/40 hover:bg-neutral-900/50 transition cursor-pointer">
              <div className="flex items-center gap-3">
                {/* Star button */}
                <button
                  onClick={(e) => handleRemove(item.symbol, e)}
                  disabled={isRemoving}
                  className="text-gold-500 hover:text-gold-400 transition-colors"
                  title="Remove from watchlist"
                >
                  <svg className="w-4 h-4" fill="currentColor" viewBox="0 0 24 24">
                    <g><polygon points="12.00,3.20 14.29,9.24 20.75,9.56 15.71,13.61 17.41,19.84 12.00,16.30 6.59,19.84 8.29,13.61 3.25,9.56 9.71,9.24" /></g>
                  </svg>
                </button>

                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-semibold text-white text-sm">{item.symbol}</span>
                    <span className={`px-1.5 py-0.5 rounded text-[9px] font-bold uppercase ${
                      item.assetType === "CRYPTO"
                        ? "bg-amber-500/20 text-amber-400"
                        : "bg-blue-500/20 text-blue-400"
                    }`}>
                      {item.assetType === "CRYPTO" ? "Crypto" : "Stock"}
                    </span>
                  </div>
                  <p className="text-[10px] text-neutral-500 truncate max-w-[100px]">{item.name}</p>
                </div>
              </div>

              <div className="text-right">
                <p className="text-sm font-medium text-white">
                  {item.currentPrice != null ? formatCurrency(item.currentPrice) : "--"}
                </p>
                <div className={`inline-flex items-center gap-1 px-1.5 py-0.5 rounded text-[10px] font-semibold ${changeBg} ${changeColor}`}>
                  {isPositive ? "↑" : "↓"} {Math.abs(priceChange).toFixed(2)}%
                </div>
              </div>
            </div>
          </Link>
        );
      })}
    </div>
  );
}

