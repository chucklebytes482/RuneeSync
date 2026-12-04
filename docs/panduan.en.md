---
nama: RuneeSync
ringkas: Sync device folders with GitHub and Google Drive.
ikon: ../app/src/main/res/mipmap-xxxhdpi/ic_launcher.png
urutan: 1
---

## Install

1. Download the APK with the download button on this page.
2. Check the APK's SHA-256 against `CHECKSUMS.txt` and the certificate against `CERT_FINGERPRINT.txt` from the release page.
3. Open the APK on Android 8 or newer. Allow installs from this source if asked.

## Use

1. Add a GitHub account. Create a fine-grained PAT with Contents access to the repositories you want. Write access is needed to change files.
2. Or connect Google Drive.
3. Pick a device folder, then sync it to a repository or Drive. Use "Sync now" for a one-time run.
4. Turn on the schedule per folder if you want automatic sync.
5. Use "Mirror" to match a Drive folder to the device. Items missing on the device are moved to Drive Trash.

## Permissions

- Internet: to reach GitHub and Google Drive.
- All files access: to read and write the device folders you add. The app only uses folders you add.

## Common problems

- No connection: check your internet. The saved list stays readable.
- PAT invalid: create a new PAT, then add the account again.
- Folder can't be read: grant All files access in Android Settings, then pick the folder again.
- Files deleted on GitHub: they are removed by a commit on that branch. The history stays in Git.
