# Contributing

By contributing you agree your work is licensed under the [Apache License 2.0](LICENSE).

## Branching: git-flow

| Branch | Purpose | Branches from → merges into |
|---|---|---|
| `main` | Released code only; every commit is a tagged release | — |
| `develop` | Integration branch; next release | — |
| `feature/<topic>` | New work | `develop` → `develop` |
| `release/<x.y.z>` | Stabilise, bump version, update CHANGELOG | `develop` → `main` **and** `develop` |
| `hotfix/<x.y.z>` | Urgent fix on a release | `main` → `main` **and** `develop` |

Rules of thumb
- Never commit directly to `main`. Day-to-day work goes through `feature/*` → `develop`.
- Merge with `--no-ff` so branch history stays visible.
- Tag releases on `main` as `vX.Y.Z` (annotated).
- The `git flow` CLI is optional; plain git works:

```bash
# feature
git switch develop && git switch -c feature/per-contact-language
...commit...
git switch develop && git merge --no-ff feature/per-contact-language && git branch -d feature/per-contact-language

# release
git switch -c release/0.2.0 develop
# bump versionName/versionCode in app/build.gradle.kts, update CHANGELOG.md
git switch main && git merge --no-ff release/0.2.0 && git tag -a v0.2.0 -m "Rosetta SMS 0.2.0"
git switch develop && git merge --no-ff release/0.2.0 && git branch -d release/0.2.0

# hotfix
git switch -c hotfix/0.2.1 main
...fix, bump, CHANGELOG...
git switch main && git merge --no-ff hotfix/0.2.1 && git tag -a v0.2.1 -m "0.2.1"
git switch develop && git merge --no-ff hotfix/0.2.1 && git branch -d hotfix/0.2.1
```

Publishing a release (changelog, tag, GitHub release with APKs) is automated — see [docs/RELEASING.md](docs/RELEASING.md).

## Commits
[Conventional Commits](https://www.conventionalcommits.org/): `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `build:`, `chore:`. Imperative, ≤72 chars subject.

## Before opening a PR
- `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- Rule/logic changes come with tests in `app/src/test`.
- User-visible changes are noted under *Unreleased* in `CHANGELOG.md`.
- Anything that reads, stores or sends message content must be reflected in `docs/PRIVACY.md`.
