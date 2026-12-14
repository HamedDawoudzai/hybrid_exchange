# Third-Party Notices

The root [LICENSE](LICENSE) (MIT, © 2025-2026 Hamed Dawoudzai) covers the original code and
documentation in this repository. It does **not** cover the third-party material listed here,
which remains under its own license and copyright.

## 1. Third-party material included in this repository

None. All code, icons and graphics in this repository are original work covered by the root
MIT license. Icons are drawn from basic SVG shapes (lines, circles, rectangles, polygons) and the
brand mark (`exchange-frontend/src/components/brand/BrandMark.tsx`) is drawn from SVG circles and
text. The UI uses the operating system's font stack; no web fonts or image files are included.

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
