# Test setup: several add-ons, real Trakt and Simkl accounts

How features that depend on servers of others are tested. Limits come from [api-limits.md](architecture/api-limits.md), rules from [data-architecture.md](architecture/data-architecture.md).

## Three levels

| Level    | Against                                                | Runs                                           | Answers                                                       |
| -------- | ------------------------------------------------------ | ---------------------------------------------- | ------------------------------------------------------------- |
| Scripted | Add-ons and services in memory, virtual clock          | Every `dodoVerify`                             | Is our logic right, also in rare and slow cases?              |
| Local    | Several fixture add-ons on this computer, real network | In the live check on TV and phone              | Does it feel right when one add-on is slow or gone?           |
| Real     | Public add-ons, dedicated Trakt and Simkl accounts     | By hand, at the end of a feature and a release | Do the real services behave as we assumed in the level above? |

A difference found on the real level becomes a scripted case first and is fixed then. The real level is never part of `dodoVerify` or CI.

## Several add-ons at once

### The cast

The same add-ons exist scripted and local, with the same names. Each one has a single job, so a failure points to its cause.

| Add-on             | Behaviour                                                                                                  | Proves                                                               |
| ------------------ | ---------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------- |
| `main`             | Catalogs, metadata, streams, subtitles, similar titles; fast and complete                                  | The normal case                                                      |
| `overlap`          | Same titles as `main` with other names, artwork and missing fields                                         | Merging in add-on order, no duplicate cards or rows                  |
| `streams`          | Streams with `bingeGroup` and `proxyHeaders`; locally also dozens of subtitles                             | Lists per add-on, next episode, long subtitle lists                  |
| `twin-a`, `twin-b` | One manifest ID at two URLs with different settings                                                        | Identity by URL                                                      |
| `slow`             | Correct answers after 8 seconds                                                                            | Nobody waits for it, late content does not move focus                |
| `flaky`            | A fixed sequence: 500, 429 with `Retry-After`, then correct                                                | Retries, distance between them                                       |
| `down`             | Never answers, or refuses the connection                                                                   | Rest after three failures, name in the message                       |
| `broken`           | Invalid JSON, missing required fields, wrong types                                                         | One bad entry does not take the others with it                       |
| `large`            | 20 catalogs with 1,000 titles each                                                                         | Paging, memory, holding Right in a row                               |
| `live`             | Channels with and without programme data                                                                   | Live TV without progress                                             |
| `anime`            | Anime as separate titles that each start at episode 1, with references to `main`                           | Matching seasons and specials, renumbering, contradicting references |
| `collections`      | Tabs, rows, nested and empty collections; sources with and without an add-on ID; the older video-list form | Collection pages, source resolution and empty parts                  |

Behaviour depends only on the request and its count, never on chance.

### Fixed line-ups

| Line-up  | Add-ons                                                   | Use                                |
| -------- | --------------------------------------------------------- | ---------------------------------- |
| `normal` | `main`, `overlap`, `streams`                              | Every feature                      |
| `rough`  | `normal` plus `slow`, `flaky`, `down`, `broken`           | Every feature that loads something |
| `many`   | `rough` plus `twin-a`, `twin-b`, `large`, `live`, `anime` | Request budget, speed, Home        |

Checks for every line-up: the first content does not wait for the slowest add-on; order stays as set by the user; the number of requests is within the [budget](architecture/data-architecture.md#request-budget); parallel requests stay within the limits.

### Collections

`collections` uses port **8782** and appears as **Paper Reel** in the app. It proves tabs and rows, direct and nested items, both empty forms, sources named by manifest ID or address, sources without `addonId`, and the older form of a movie whose videos name other titles. Start it beside its sources with `pnpm --filter @dodostream/test-addons start --only collections,main,overlap`. It is deliberately not in a fixed line-up, so their requests and content stay unchanged.

### Building it

- **Scripted:** `AppTest` works with a list of test add-ons. Each has its own host, such as `slow.test`, and delays on the test clock, so eight seconds cost nothing.
- **Local:** [`packages/test-addons`](../packages/test-addons/README.md) starts a line-up with one command, on ports 8770 to 8782. Every add-on gets **its own port**, because our limit of parallel requests counts per host and port; paths on one port would share it. The `/manifest.json` of each add-on is its only readiness probe. A refused connection is tested by installing `down` and restarting with `--without down`.
- **Installing on a device** uses the normal `stremio://` link, opened through agent-device. No test-only entrance in the app.
- **Real add-ons:** the maintainer keeps their list in `test-accounts.local.json` at the top of the repository. It is git-ignored, and names and URLs never appear in the repository, logs, evidence or screenshots.

## Trakt and Simkl accounts

### Accounts

| Account             | Content                                               | Used by                                       |
| ------------------- | ----------------------------------------------------- | --------------------------------------------- |
| Trakt `robot`       | Empty; every run fills and cleans it                  | Automated run                                 |
| Trakt `living room` | Grown by hand: series, repeats, old and unknown dates | First connection, live check with two devices |
| Simkl `robot`       | Empty; every run fills and cleans it                  | Automated run                                 |
| Simkl `living room` | Like Trakt's, with completed series                   | First connection, both services at once       |

- All are free accounts created only for this. **A private account is never used**, not even for reading.
- The maintainer creates them and confirms the sign-in codes. Agents never handle passwords.
- Repeat viewings on Simkl need PRO or VIP. Until such an account exists they are tested only scripted and count as unproven.
- The test uses its own registered API client. Trakt removes registrations after 30 days without use.

### Protection against the wrong account

A test that cleans up can empty a real library. Therefore, before the first write of every run:

1. The run reads who is signed in and compares it with the expected user in the local file. No match, or no expected user: stop.
2. It stops if a `robot` account holds more than 50 entries, because then it is not a robot account.
3. Only `robot` accounts may be cleaned. For `living room` the runner has no code that deletes everything.

### Secrets

- User names, tokens and client keys live in `test-accounts.local.json` at the top of the repository, written with rights for the owner only.
- Tokens never go into logs, recorded answers, build files or the APK. On a device one signs in through the app, as a user does.

### Scripted services

`FakeTrakt` and `FakeSimkl` are small servers in memory **with a state**: what is sent can be fetched again. They know the properties that hurt: Trakt accepts duplicates, Simkl locks writes for 20 seconds and has no list of deletions, both limit requests. The random sequences of the sync comparison run against them.

Answers of the real services are recorded from the `robot` accounts, cleaned of user names and IDs, and stored as test files. They keep the fakes honest.

### The real run

One command, started by hand, for one service or both. It runs on the JVM with the real sync engine, without a device.

| Case                                 | Expected                                                  |
| ------------------------------------ | --------------------------------------------------------- |
| First connection, both sides filled  | United, nothing deleted                                   |
| Second run without changes           | One request, nothing written                              |
| Two app databases on one account     | Both agree after each has synced; stands for TV and phone |
| Deleted on one side                  | Gone on the other, other viewings of the title stay       |
| Same episode watched twice           | Two entries here, one on a free account, without an error |
| Connection lost after sending        | No duplicate                                              |
| Token expired or withdrawn           | Refreshed, or a clear request to sign in again            |
| Trakt and Simkl connected together   | No entry multiplies, none returns to its origin           |
| Two profiles with different accounts | Nothing crosses over                                      |

The account lies under `trakt-robot` or `simkl-robot` in the local file (`user`, `mayBeEmptied`, `access`, `refresh`, `expiresAt`). Without `mayBeEmptied: true` it only reads. `trakt` or `simkl` instead of `both` runs one service alone:

```bash
./gradlew :core:data:desktopTest -Pdodo.realRun=both
```

The client IDs come from `.env`, see [CONTRIBUTING.md](../CONTRIBUTING.md).

The answers lie in `build/evidence/service-answers/` afterwards. That folder is ignored and never committed as it is.

The run counts its requests and stops at 200 per service (_start value_); free Simkl accounts have 500 a day. It writes at most once a second.

What the runs found out about the services is in [API limits](architecture/api-limits.md) and in the fakes. Trakt VIP and Simkl PRO could not be measured.

## Before a release

One full real run, and one evening of normal use with `living room` on TV and phone.
