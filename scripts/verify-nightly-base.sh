#!/usr/bin/env bash
# Run in a full checkout, immediately before publishing a nightly. Never publish
# a branch tip older than the latest stable APK's actual source commit.
set -euo pipefail
: "${GITHUB_SHA:?Missing build commit}"
: "${GITHUB_REF_NAME:?Missing branch name}"
git fetch --no-tags origin "$GITHUB_REF_NAME"
if [[ "$(git rev-parse FETCH_HEAD)" != "$GITHUB_SHA" ]]; then
  echo '::error::This build is no longer the branch tip; refusing to replace the nightly.'
  exit 1
fi
stable_tag=$(gh release view --json tagName --jq .tagName)
[[ -n "$stable_tag" ]] || { echo '::error::Cannot identify the latest stable release.'; exit 1; }
stable_commit=$(gh release view "$stable_tag" --json body --jq .body | sed -nE 's/.*APK build source commit: ([0-9a-f]{40}).*/\1/p' | head -n 1)
if [[ -z "$stable_commit" ]]; then
  # Ordinary releases use their tag. The 1.0.2 re-release instead records its
  # replacement APK commit in release notes while retaining its original tag.
  stable_commit=$(git rev-parse --verify "refs/tags/${stable_tag}^{commit}")
fi
if [[ ! "$stable_commit" =~ ^[0-9a-f]{40}$ ]] || ! git cat-file -e "${stable_commit}^{commit}" 2>/dev/null; then
  echo '::error::The latest stable APK source commit cannot be verified; refusing to publish.'
  exit 1
fi
if ! git merge-base --is-ancestor "$stable_commit" "$GITHUB_SHA"; then
  echo "::error::Nightly does not contain latest stable $stable_tag ($stable_commit); refusing to publish."
  exit 1
fi
printf 'Latest stable: %s; source commit: %s\n' "$stable_tag" "$stable_commit"
printf 'STABLE_TAG=%s\nSTABLE_SOURCE=%s\n' "$stable_tag" "$stable_commit" >> "${GITHUB_ENV:?}"
