// ESLint flat config for Next.js 16 (`next lint` was removed in Next.js 16).
import nextCoreWebVitals from "eslint-config-next/core-web-vitals";
import nextTypescript from "eslint-config-next/typescript";

const config = [
  ...nextCoreWebVitals,
  ...nextTypescript,
  {
    rules: {
      // React Compiler readiness rules introduced in eslint-plugin-react-hooks v7. They flag
      // pre-existing patterns (state resets inside effects, Date.now() during render) that work
      // today but need careful refactoring without frontend tests. Kept visible as warnings
      // until that cleanup is done; see ROADMAP.md "Cross-cutting housekeeping".
      "react-hooks/set-state-in-effect": "warn",
      "react-hooks/purity": "warn",
      "react-hooks/preserve-manual-memoization": "warn",
    },
  },
  {
    ignores: [".next/**", "out/**", "node_modules/**", "next-env.d.ts"],
  },
];

export default config;
