# Build PAGAL PARTY 2 APK for free with GitHub Actions

1. Create a new GitHub repository (private is fine).
2. Extract this ZIP on your phone and upload the **contents** of the extracted folder to the repository root. Do not upload only the ZIP file.
3. Keep the `.github/workflows/build-apk.yml` file and all project files in the repository.
4. Open the repository's **Actions** tab. Select **Build PAGAL PARTY 2 APK** and tap **Run workflow** (or wait for the first push build).
5. When the run finishes successfully, open it and download the `PAGAL-PARTY-2-debug-APK` artifact. Extract the downloaded artifact ZIP to get the APK.

The workflow builds a debug APK. It is suitable for testing and sideloading, but it is not a Play Store release-signed APK. The workflow creates a temporary debug keystore during each run, so a later build may not be able to update-install over an APK from an earlier run; uninstall the old test APK first if Android reports a signature mismatch.

The workflow requests Android SDK platform 37 and Build Tools 37.0.0 to match this project's `compileSdk` setting. If those packages are unavailable on the runner, the build will stop at SDK installation and the project SDK configuration will need updating.
