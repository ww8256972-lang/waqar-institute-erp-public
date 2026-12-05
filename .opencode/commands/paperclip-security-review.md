---
description: Run a Paperclip security review
agent: paperclip-security-reviewer
---

Run a security review for: $ARGUMENTS

Threat-model the change; review auth, crypto, input handling, API surface, dependencies, secrets, and agent-tool use. Produce evidence-backed findings (severity, impact, fix), never bare grep hits. Record with `paperclipCreateIssue` / `paperclipAddComment` / `paperclipCreateApproval`. Use a confidential workflow for any vulnerability details. PASS/FAIL/NOT TESTED with evidence.
