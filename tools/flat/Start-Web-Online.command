#!/bin/bash
set -eu
cd "$(dirname "$0")"
export DKU_CHANNELS=1
exec bash Web/Start-Web.command
