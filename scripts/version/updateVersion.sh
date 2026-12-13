#!/usr/bin/env bash
# updateVersion.sh - stamp the version from version-*.txt into the pom (the project, its parent references and
# the plugin's dependency on dart-lang). SonarQube shows this version under Administration > Marketplace.
# Usage: ./scripts/version/updateVersion.sh [--version X.Y.Z[-N]]
# Changes the working tree; resetVersion.sh puts the committed version back. Without a version-*.txt and no --version
# it leaves the poms alone.
set -euo pipefail

VERSION=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --version) VERSION="${2:?--version needs a value}"; shift 2 ;;
    -h|--help) grep '^#' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "error: unknown argument '$1' (see --help)" >&2; exit 1 ;;
  esac
done

REPO="$(git -C "$(dirname "${BASH_SOURCE[0]}")" rev-parse --show-toplevel)"
cd "$REPO"

if [[ -z "$VERSION" ]]; then
  VERSION_FILE=$(ls version-*.txt 2>/dev/null | head -n1 || true)
  if [[ -z "$VERSION_FILE" ]]; then
    echo "No version-*.txt found; poms left as they are." >&2
    exit 0
  fi
  VERSION=$(grep '^version=' "$VERSION_FILE" | head -n1 | cut -d'=' -f2-)
fi
if ! [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ ]]; then
  echo "error: '$VERSION' is not a version this script stamps" >&2
  exit 1
fi

# Every <version> that follows <artifactId>sonar-entra-auth (with an optional <groupId> between) is ours:
# the project's own version (a dependency on another artifact keeps its own).
for pom in pom.xml; do
  perl -0777 -pi -e 's{(<artifactId>sonar-entra-auth</artifactId>\s*(?:<groupId>[^<]*</groupId>\s*)?<version>)[^<]*(</version>)}{${1}'"$VERSION"'${2}}g' "$pom"
done
echo "Stamped version $VERSION into the poms"
