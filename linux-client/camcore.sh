#!/bin/bash
# Camcore Suite Linux Client - Shell Script Wrapper
# This script launches the Electron application

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Check if electron is available
if [ -f "$SCRIPT_DIR/node_modules/.bin/electron" ]; then
    exec "$SCRIPT_DIR/node_modules/.bin/electron" . --no-sandbox "$SCRIPT_DIR"
elif [ -f "$SCRIPT_DIR/node_modules/electron/dist/electron" ]; then
    exec "$SCRIPT_DIR/node_modules/electron/dist/electron" . --no-sandbox
else
    echo "Error: Electron not found. Please run 'npm install' first."
    exit 1
fi