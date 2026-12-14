import { useId } from "react";

interface BrandMarkProps {
  /** Size and effect classes, e.g. "w-12 h-12". The mark scales to its box. */
  className?: string;
  /** Accessible label. */
  title?: string;
}

/**
 * Brand mark for the fictional "HD Investing" simulator brand: a gold double ring around a serif
 * "HD" monogram. Original artwork for this project, drawn with plain SVG shapes and text; it uses
 * no image files and no web fonts, so it renders offline.
 */
export function BrandMark({ className = "", title = "HD Investing (simulated platform)" }: BrandMarkProps) {
  const gradientId = `brand-gold-${useId().replace(/:/g, "")}`;

  return (
    <svg viewBox="0 0 100 100" role="img" aria-label={title} className={className}>
      <defs>
        <linearGradient id={gradientId} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stopColor="#c9a962" />
          <stop offset="55%" stopColor="#d4af37" />
          <stop offset="100%" stopColor="#a38429" />
        </linearGradient>
      </defs>
      <circle cx="50" cy="50" r="46" fill="#0a0a0a" stroke={`url(#${gradientId})`} strokeWidth="3" />
      <circle cx="50" cy="50" r="39" fill="none" stroke={`url(#${gradientId})`} strokeWidth="1" opacity="0.55" />
      <text
        x="50"
        y="57"
        textAnchor="middle"
        fontFamily="Georgia, 'Times New Roman', serif"
        fontSize="32"
        fontWeight="600"
        letterSpacing="1"
        fill={`url(#${gradientId})`}
      >
        HD
      </text>
      <line x1="32" y1="66" x2="68" y2="66" stroke={`url(#${gradientId})`} strokeWidth="1.5" />
    </svg>
  );
}
