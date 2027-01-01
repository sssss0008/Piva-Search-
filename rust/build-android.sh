#!/usr/bin/env sh
# Builds libpiva_core.so into the app. Needs the Android NDK and: cargo install cargo-ndk
set -e
cd "$(dirname "$0")/piva_core"
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 --platform 24 -o ../../app/src/main/jniLibs build --release
