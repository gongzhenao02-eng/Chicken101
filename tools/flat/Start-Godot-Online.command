#!/bin/bash
set -eu
cd "$(dirname "$0")"
export DKU_CHANNELS=1
exec "./Godot/DKU Online 2.5D.app/Contents/MacOS/DKU Online 2.5D"
