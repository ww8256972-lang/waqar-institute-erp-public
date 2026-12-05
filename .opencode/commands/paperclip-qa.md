---
description: Verify a Paperclip issue against acceptance criteria
agent: paperclip-qa
---

Verify $ARGUMENTS against its acceptance criteria.

Use `paperclipGetIssue`, `paperclipListComments`, `paperclipListIssueApprovals`. Run relevant tests. Record a structured PASS/FAIL/NOT TESTED verdict with evidence via `paperclipAddComment` / `paperclipUpdateIssue`. Never mark PASS without evidence.
