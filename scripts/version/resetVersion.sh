#!/usr/bin/env bash
# resetVersion.sh - put the poms back to the committed base version (0.1.0) after updateVersion.sh.
# Usage: ./scripts/version/resetVersion.sh
# Changes the working tree.
set -euo pipefail
exec bash "$(dirname "${BASH_SOURCE[0]}")/updateVersion.sh" --version 0.1.0
