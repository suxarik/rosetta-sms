# Releasing

Releases follow [git-flow](../CONTRIBUTING.md#branching-git-flow); publishing is automated by
[`.github/workflows/release.yml`](../.github/workflows/release.yml) when a `v*` tag is pushed.

## Cut a release

```bash
git switch -c release/0.2.0 develop

# 1. bump versionName (and versionCode) in app/build.gradle.kts
# 2. in CHANGELOG.md: rename [Unreleased] → [0.2.0] - YYYY-MM-DD, add a fresh empty [Unreleased],
#    and update the compare links at the bottom
scripts/release-notes.sh 0.2.0 debug | less        # preview the GitHub release text
./gradlew :app:testDebugUnitTest :app:assembleDebug

git commit -am "chore(release): 0.2.0"
git switch main    && git merge --no-ff release/0.2.0
git tag -a v0.2.0 -m "Rosetta SMS 0.2.0"
git switch develop && git merge --no-ff release/0.2.0 && git branch -d release/0.2.0
git push origin main develop v0.2.0                 # the tag push triggers the workflow
```

The workflow then: checks the tag equals `versionName` → checks `CHANGELOG.md` has a `## [0.2.0]` section → runs unit tests → builds APKs for `arm64-v8a` and `armeabi-v7a` → writes `SHA256SUMS.txt` → creates the GitHub release with notes = install instructions + the changelog section. If the tag and version disagree, or the changelog section is missing, it fails before building anything.

## Dry run
Actions → **Release** → *Run workflow* (on `develop`). Builds everything and uploads the files as a workflow artifact; creates no release or tag. Use it to check the pipeline after changing it.

## Debug vs signed
| | Without secrets (current) | With signing secrets |
|---|---|---|
| APKs | **debug**, unshrunk (~30 MB) | **release**, R8-shrunk (~15–20 MB) |
| Signed with | CI's throwaway debug key (different every run) | your release key |
| GitHub release | marked **pre-release**, title "(debug build)" | normal release (pre-release only for versions like `0.3.0-rc.1`) |
| Upgrade in place | ✗ (uninstall first) | ✓ |

### Enabling signed releases
1. Create a release key **once** and back it up somewhere safe — if you lose it, existing installs can never be updated:
   ```bash
   keytool -genkeypair -v -keystore rosetta-release.jks -alias rosetta \
     -keyalg RSA -keysize 4096 -validity 10000
   base64 -i rosetta-release.jks | pbcopy     # macOS: copies the base64 text
   ```
2. In GitHub → Settings → Secrets and variables → Actions, add:
   `ROSETTA_KEYSTORE_BASE64` (the base64 text), `ROSETTA_KEYSTORE_PASSWORD`, `ROSETTA_KEY_ALIAS` (`rosetta`), `ROSETTA_KEY_PASSWORD`.
3. Before the first signed release, **install a shrunk release build on a real phone and test it** — R8 can break reflection-based libraries and the 0.1.0 shrunk build has never been run on a device.

Never commit the keystore. Local signed build for testing:

```bash
ROSETTA_KEYSTORE_FILE=/path/rosetta-release.jks ROSETTA_KEYSTORE_PASSWORD=… \
ROSETTA_KEY_ALIAS=rosetta ROSETTA_KEY_PASSWORD=… ./gradlew :app:assembleRelease
```

## Fixing a bad release
Prefer shipping a new patch version (`hotfix/0.2.1`). If a release must be withdrawn: delete the GitHub release and the tag (`git push origin :refs/tags/v0.2.0`), fix, and re-tag.
