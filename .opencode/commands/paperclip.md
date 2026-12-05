---
description: Run the Paperclip multi-agent workflow on a goal
agent: paperclip-ceo
---

Run a Paperclip multi-agent workflow for: $ARGUMENTS

Using the `paperclip` MCP server:
1. Read state: `paperclipListGoals`, `paperclipListAgents`, `paperclipListIssues`, `paperclipListProjects`.
2. Plan tasks with clear scope, acceptance criteria, and verification; keep single-assignee ownership.
3. Create issues with `paperclipCreateIssue`; update with `paperclipUpdateIssue`.
4. Delegate to subagents: `paperclip-cto`, `paperclip-architect`, `paperclip-developer`, `paperclip-qa`, `paperclip-security-reviewer`.
5. Require approval gates for governed actions (`paperclipCreateApproval`, `paperclipApprovalDecision`) and evidence-backed verification before marking done. Keep company scope. Report honestly what was done vs not tested.
