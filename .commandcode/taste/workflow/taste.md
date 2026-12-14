# Workflow

- Never commit or push automatically; the user reviews each change set and creates milestone commits themselves. Confidence: 0.9
- Treat git history as sacrosanct: no `git reset --hard`, `git clean -fd`, or forced checkout; check `git status` first and preserve uncommitted work. Confidence: 0.8
- Prefers work delivered in small, independently verifiable increments rather than one large sweeping change. Confidence: 0.75
- Do not ship placeholders or fabricated data: no stub buttons, no hard-coded demo metrics, and never report a feature as complete unless it is implemented and verified. Confidence: 0.8
- Keep tooling and build artifacts out of version control: stage only the intended files (e.g. just the new doc), and never commit directories like `.commandcode/`, `graphify-out/`, `target/`, duplicate source snapshots, or old backup/patch-note files. Confidence: 0.7
- For bug fixes, wants the smallest clean change that fixes the root cause: prefer one centralized/shared calculation over isolated hard-coded per-case workarounds, and keep the change confined to the reported problem without touching unrelated logic or the overall design. Confidence: 0.7
