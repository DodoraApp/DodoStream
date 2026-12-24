---
name: feature-delivery
description: Deliver a feature end to end from user-visible goal to PR-ready branch. Use when implementing a new feature; composes slice-development, android-interactive-verification, the final gate, and pr-handoff.
---

# Feature delivery

This skill routes; the named skills own the details.

1. Write the goal as something the user can see, and check it against the [product principles](../../../docs/product-principles.md).
2. Find the binding parts of the [blueprint](../../../docs/architecture/blueprint.md) and the [data architecture](../../../docs/architecture/data-architecture.md). If the feature changes them, settle that with the maintainer first.
3. Cut it with `slice-development`; a larger feature gets a plan in `docs/plan/`.
4. Implement with the rules in `AGENTS.md`: Dodo components, tokens, strings in every language we maintain, focus on every page.
5. Prove each slice at the lowest level that can observe it.
6. Check the interface live with `android-interactive-verification`, on TV and phone, and show the maintainer screenshots.
7. Move what stays binding into `docs/architecture/`, and delete the finished plan.
8. Run `pnpm verify`.
9. Hand off with `pr-handoff`.

The feature is done when every slice is committed, the interface was seen on a device, the gate is green, and the documents describe what was built.
