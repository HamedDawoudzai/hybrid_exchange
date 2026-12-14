# Third-Party Notices

The root [LICENSE](LICENSE) (MIT, © 2025-2026 Hamed Dawoudzai) covers the original code and
documentation in this repository. It does **not** cover the third-party material listed here,
which remains under its own license and copyright.

## 1. Third-party material included in this repository

### Heroicons v1.0.6 — inline SVG icon paths

- **What:** 17 icon outlines copied as inline `<svg><path d="…"/></svg>` markup (not a package
  dependency). Each path was checked character-for-character against the official
  `heroicons@1.0.6` npm package (`outline/*.svg`).
- **Icons used:** `arrow-down`, `calculator`, `cash`, `clipboard`, `clock`, `collection`,
  `currency-dollar`, `exclamation`, `menu`, `minus`, `plus-sm`, `presentation-chart-line`,
  `shield-check`, `star`, `trash`, `trending-up`, `x`.
- **Where:** `exchange-frontend/src/app/page.tsx`, `app/dashboard/page.tsx`,
  `app/history/page.tsx`, `app/portfolio/page.tsx`, `app/portfolio/[id]/page.tsx`,
  `app/trade/page.tsx`, `app/trade/[symbol]/page.tsx`, `components/layout/Header.tsx`,
  `components/portfolio/PortfolioCard.tsx`, `components/watchlist/WatchlistPanel.tsx`,
  `components/watchlist/WatchlistStar.tsx`. Each of these files has a comment pointing here.
- **Source:** https://github.com/tailwindlabs/heroicons (npm `heroicons@1.0.6`)
- **License:** MIT. Full text, as shipped in the package:

```
MIT License

Copyright (c) 2020 Refactoring UI Inc.

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

No other third-party code, images, fonts, icons or templates are included in the repository.
The brand mark (`exchange-frontend/src/components/brand/BrandMark.tsx`) is original artwork drawn
with SVG circles and text. The UI uses the operating system's font stack and loads no web fonts.

## 2. Dependencies downloaded at build time (not included in this repository)

These packages are fetched by npm and Maven from `package-lock.json` and `pom.xml`. They are not
committed here. Their licence texts ship inside each package (`node_modules/<name>/LICENSE`,
or the `META-INF` directory of each jar). Anyone who redistributes a **built** artifact (for
example the backend jar, which bundles its runtime jars, or a frontend build) must comply with
these licences, including their notice requirements.

### Frontend direct dependencies

| Package | Version (locked) | License |
|:--|:--|:--|
| next | 16.0.10 | MIT |
| react, react-dom | 18.3.1 | MIT |
| @tanstack/react-query | 5.90.12 | MIT |
| axios | 1.13.2 | MIT |
| recharts | 2.15.4 | MIT |
| sonner | 2.0.7 | MIT |
| zustand | 4.5.7 | MIT |
| clsx | 2.1.1 | MIT |
| tailwind-merge | 2.6.0 | MIT |
| canvas-confetti | 1.9.4 | ISC |
| tailwindcss (dev) | 3.4.19 | MIT |

Full lockfile (492 packages): 392 MIT, 35 Apache-2.0, 32 ISC, 11 BSD-2/3-Clause, plus a few
others. Notable non-permissive entries: the optional `@img/sharp-libvips-*` native binaries
(LGPL-3.0-or-later, used by Next.js image optimisation, which this project does not use) and
`axe-core` (MPL-2.0, development-only lint dependency).

### Backend runtime dependencies (bundled into the built jar, 81 jars)

Mostly Apache-2.0 (Spring Boot 3.2, Spring Framework, Tomcat, Jackson, JJWT, Micrometer).
Others: Hibernate ORM 6.3 (LGPL-2.1-or-later), Logback 1.4 (EPL-1.0 / LGPL-2.1 dual),
H2 2.2 (MPL-2.0 / EPL-1.0 dual), PostgreSQL JDBC 42.6 (BSD-2-Clause), SLF4J (MIT),
Jakarta Persistence/Annotation/Transaction/XML Binding APIs (EPL-2.0, EDL-1.0, GPL-2.0 with
Classpath Exception), AspectJ weaver (EPL-2.0), ANTLR runtime (BSD). Lombok (MIT) is used at
compile time only and excluded from the jar.

## 3. Material removed from the repository

- `exchange-frontend/public/HD_investing_logo.png` and its duplicate
  `exchange-frontend/photos/HD_investing_logo.png`. Embedded C2PA metadata identified the image
  as generated with ChatGPT (GPT-4o); its redistribution rights could not be established, so it
  was replaced by the original `BrandMark` component. The file remains in earlier Git commits.
- An animated loading-spinner SVG matching a common Tailwind CSS documentation snippet of
  unverified licence, used in `components/ui/Button.tsx`, `components/portfolio/PortfolioCard.tsx`
  and `app/portfolio/[id]/page.tsx`; replaced everywhere by a CSS border spinner.
