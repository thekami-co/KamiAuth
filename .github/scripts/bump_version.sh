#!/usr/bin/env bash
set -euo pipefail

BUILD_FILE="app/build.gradle.kts"

CURRENT_CODE=$(grep -oP 'versionCode = \K[0-9]+' "$BUILD_FILE")
CURRENT_NAME=$(grep -oP 'versionName = "\K[^"]+' "$BUILD_FILE")

MAJOR=$(echo "$CURRENT_NAME" | cut -d. -f1)
MINOR=$(echo "$CURRENT_NAME" | cut -d. -f2)
PATCH=$(echo "$CURRENT_NAME" | cut -d. -f3)

NEW_PATCH=$((PATCH + 1))
NEW_MINOR=$MINOR
NEW_MAJOR=$MAJOR

if [ "$NEW_PATCH" -gt 9 ]; then
  NEW_PATCH=0
  NEW_MINOR=$((MINOR + 1))
fi

NEW_NAME="${NEW_MAJOR}.${NEW_MINOR}.${NEW_PATCH}"
NEW_CODE=$((CURRENT_CODE + 1))

sed -i "s/versionCode = ${CURRENT_CODE}/versionCode = ${NEW_CODE}/" "$BUILD_FILE"
sed -i "s/versionName = \"${CURRENT_NAME}\"/versionName = \"${NEW_NAME}\"/" "$BUILD_FILE"

echo "Bumped version: ${CURRENT_NAME} (code ${CURRENT_CODE}) -> ${NEW_NAME} (code ${NEW_CODE})"
