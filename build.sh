#!/usr/bin/env bash
# Local build (needs Flutter + Android SDK). Output: appprivacy/build/app/outputs/flutter-apk/app-release.apk
set -euo pipefail
flutter create --org com.internal --project-name appprivacy --platforms android appprivacy
python3 setup_android.py appprivacy
cd appprivacy && flutter build apk --release
echo "APK: $(pwd)/build/app/outputs/flutter-apk/app-release.apk"
