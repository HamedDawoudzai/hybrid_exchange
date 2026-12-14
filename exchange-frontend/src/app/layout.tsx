import React from "react";
import type { Metadata } from "next";
import "./globals.css";
import { Providers } from "./providers";
import { Header } from "@/components/layout/Header";
import { Footer } from "@/components/layout/Footer";
import { SimulationBanner } from "@/components/layout/SimulationBanner";

export const metadata: Metadata = {
  title: "HybridExchange - Simulated Stock & Crypto Exchange",
  description:
    "A simulated stock and crypto exchange with fictional instruments, synthetic market data and virtual currency.",
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="en">
      <body className="font-sans antialiased">
        <Providers>
          <div className="flex flex-col min-h-screen">
            <SimulationBanner />
            <Header />
            <main className="flex-1">{children}</main>
            <Footer />
          </div>
        </Providers>
      </body>
    </html>
  );
}