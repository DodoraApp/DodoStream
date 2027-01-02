---
name: pr-handoff
description: Prepare the branch, title, and draft PR body for substantive finished work. Use when a change touching runtime code, tests, build config, or behavior-impacting docs is verified and ready for review; output is a PR-ready block, created only after user approval.
---

# PR handoff

## Collect

- Branch: `fix|feat|chore/<topic>`.
- Title: a Conventional Commit. Pull requests are squashed, so the title becomes the commit that the release notes are made from: write it for a user of the app.
- What's New: a `feat` that people notice has its entry in `News.kt`, or the body says why it needs none.
- Body: the headings of `.github/PULL_REQUEST_TEMPLATE.md`, filled from the evidence of the slices: what changed, why, what was run and seen, what was not run.

## Emit

Show branch, title and body in one fenced block, so that the user can review the exact payload.

## Write gate

Push and create the pull request only after the user approved exactly that block. Never merge and never approve: that is up to people.
