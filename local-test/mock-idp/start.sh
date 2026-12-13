#!/usr/bin/env bash
# start.sh - run the mock identity provider on 127.0.0.1:9200 (see README.md).
# Usage: ./local-test/mock-idp/start.sh
exec node "$(dirname "$0")/server.mjs"
