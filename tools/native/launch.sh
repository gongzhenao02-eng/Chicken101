#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
case "${1:-app}" in
  web)
    python3 tools/native/build.py
    echo "http://127.0.0.1:8092/native/"
    exec python3 -m http.server 8092 --bind 127.0.0.1 --directory dku-online ;;
  app)
    python3 tools/native/build.py
    exec godot --path build/native/app ;;
  export)
    python3 tools/native/build.py
    python3 tools/native/package.py
    godot --headless --path build/native/desktop --import
    for preset in 'Linux' 'macOS' 'Windows Desktop'; do
      godot --headless --path build/native/desktop --export-release "$preset"
    done ;;
  rollback)
    echo "Original entries retained. Native saves stay separate. Opening the previous desktop entry."
    exec godot --path godot ;;
  *) echo 'app | web | export | rollback'; exit 2 ;;
esac
