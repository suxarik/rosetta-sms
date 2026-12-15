#!/usr/bin/env bash
# Prints GitHub release notes for a version: install blurb + that version's CHANGELOG.md section.
# Usage: scripts/release-notes.sh <version> <debug|signed>      e.g. scripts/release-notes.sh 0.2.0 signed
# Fails if CHANGELOG.md has no (non-empty) section for the version, so a release can't go out undocumented.
set -euo pipefail

version="${1:?usage: release-notes.sh <version> <debug|signed>}"
kind="${2:?usage: release-notes.sh <version> <debug|signed>}"
repo="${GITHUB_REPOSITORY:-suxarik/rosetta-sms}"
cd "$(dirname "$0")/.."

section="$(awk -v h="## [$version]" '
  index($0, h) == 1 { f = 1; next }
  /^## \[/          { f = 0 }
  /^\[[^]]+\]: /    { f = 0 }
  f' CHANGELOG.md)"
if [[ -z "$(printf '%s' "$section" | tr -d '[:space:]')" ]]; then
  echo "error: CHANGELOG.md has no section '## [$version]' (or it is empty)" >&2
  exit 1
fi

case "$kind" in
  debug)
    prefix="rosetta-sms-v$version-debug"
    cat <<EOT
> ⚠️ **Debug build — early software.** Meant for testing and signed with a debug key. Not a production release.

EOT
    ;;
  signed) prefix="rosetta-sms-v$version" ;;
  *) echo "error: kind must be 'debug' or 'signed'" >&2; exit 1 ;;
esac

cat <<EOT
## Download

| File | For |
|---|---|
| \`$prefix-arm64-v8a.apk\` | Almost every phone from the last ~8 years — **start here** |
| \`$prefix-armeabi-v7a.apk\` | Older 32-bit phones |
| \`SHA256SUMS.txt\` | Checksums (\`shasum -a 256 -c SHA256SUMS.txt\`) |

**Install:** download the APK on your phone, open it and allow installing from this source (or \`adb install -r <file>\`). Requires Android 8.0+. Then open **Rosetta SMS → Home** and grant *Notification access*.
EOT

if [[ "$kind" == debug ]]; then
  cat <<'EOT'

Debug builds from different machines/CI runs are signed with different keys; Android refuses to update across keys, so uninstall first when switching.
EOT
fi

cat <<EOT

Everything is processed on the device; the app only uses the network to download language packs. See [docs/PRIVACY.md](https://github.com/$repo/blob/main/docs/PRIVACY.md).

---

$section

**Full changelog**: https://github.com/$repo/blob/main/CHANGELOG.md
EOT
