// Allure 3 config, picked up by allure-maven (mvn allure:report / allure:serve) from the project root
// and by the quality gate: .allure/bin/allure quality-gate target/allure-results --config allurerc.mjs
// (allure-maven ignores the gate's exit code, so CI runs that command as its own step).
// A plain object on purpose: allure-maven wraps this file in its own generated config,
// where the "allure" package (defineConfig) cannot be imported.

const BLOCKING_SEVERITIES = ["blocker", "critical"];

const severityOf = (tr) => tr.labels.find((label) => label.name === "severity")?.value ?? "normal";

export default {
  name: "Toolshop API tests",
  // runs kept in .allure/history/report/history.jsonl (trends, history and "new failed" in the report);
  // CI restores the file from the published report on GitHub Pages before each run
  historyLimit: 20,
  qualityGate: {
    rules: [
      {
        // Any failed or broken BLOCKER / CRITICAL test fails the gate (exit code 1, CI job red).
        // NORMAL / MINOR / TRIVIAL failures are shown in the report but do not block.
        // Only the last attempt of a retried test counts (Surefire reruns a failed test once).
        id: "blocker-and-critical",
        maxFailures: 0,
        filter: (tr) => BLOCKING_SEVERITIES.includes(severityOf(tr)),
      },
      {
        // An empty results directory (compile error, crashed JVM) must not pass the gate.
        id: "suite-ran",
        minTestsCount: 1,
      },
    ],
  },
};
