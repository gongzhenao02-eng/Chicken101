#!/bin/bash
cd -- "$(dirname -- "$0")" || exit 1
bash ./run.sh
status=$?
if [ "$status" -ne 0 ] && [ -t 0 ]; then
    read -r -p "Press Enter to close this window..."
fi
exit "$status"

