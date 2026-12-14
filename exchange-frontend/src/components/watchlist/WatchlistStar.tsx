"use client";

import { useState, useEffect } from "react";
import { useWatchlist, useIsInWatchlist } from "@/hooks/useWatchlist";
import { toast } from "sonner";

interface WatchlistStarProps {
  symbol: string;
  size?: "sm" | "md" | "lg";
}

export function WatchlistStar({ symbol, size = "md" }: WatchlistStarProps) {
  const { inWatchlist, isLoading: isCheckingWatchlist } = useIsInWatchlist(symbol);
  const { addToWatchlist, removeFromWatchlist, isAdding, isRemoving } = useWatchlist();
  const [isInList, setIsInList] = useState(false);

  useEffect(() => {
    setIsInList(inWatchlist);
  }, [inWatchlist]);

  const sizeClasses = {
    sm: "w-4 h-4",
    md: "w-5 h-5",
    lg: "w-6 h-6",
  };

  const handleToggle = async (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();

    if (isAdding || isRemoving || isCheckingWatchlist) return;

    try {
      if (isInList) {
        await removeFromWatchlist(symbol);
        setIsInList(false);
        toast.success(`Removed ${symbol} from watchlist`);
      } else {
        await addToWatchlist(symbol);
        setIsInList(true);
        toast.success(`Added ${symbol} to watchlist`);
      }
    } catch (err: unknown) {
      const message = (err as { response?: { data?: { message?: string } } }).response?.data?.message;
      toast.error(message || "Failed to update watchlist");
    }
  };

  const isLoading = isAdding || isRemoving || isCheckingWatchlist;

  return (
    <button
      onClick={handleToggle}
      disabled={isLoading}
      className={`transition-all duration-200 ${
        isLoading ? "opacity-50 cursor-not-allowed" : "hover:scale-110"
      } ${isInList ? "text-gold-500" : "text-neutral-500 hover:text-gold-400"}`}
      title={isInList ? "Remove from watchlist" : "Add to watchlist"}
    >
      <svg
        className={sizeClasses[size]}
        fill={isInList ? "currentColor" : "none"}
        stroke="currentColor"
        viewBox="0 0 24 24"
      >
        <g
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeWidth={1.5}><polygon points="12.00,3.20 14.29,9.24 20.75,9.56 15.71,13.61 17.41,19.84 12.00,16.30 6.59,19.84 8.29,13.61 3.25,9.56 9.71,9.24" /></g>
      </svg>
    </button>
  );
}

