<!-- 自动识别和备份适用于 Android 1.6.0 起的版本。 -->
# Jicun · 暨存

> Keep a record of every effort.

Jicun is an Android app for students organising evidence for comprehensive student assessments (综测). Photograph certificates as you receive them, organise them into the five assessment categories, and export photos and a checklist by academic year when it is time to submit.

No account or sign-in is required. Records and photos stay on your phone, and everyday capture, browsing, and export work offline.

**[Download from the website](https://l0x0hhh.github.io/JICUN/)** · [GitHub Releases](https://github.com/l0x0hhh/zongce/releases/latest) · [Report an issue](https://github.com/l0x0hhh/zongce/issues) · [简体中文](README.md)

## Install and update

Requires **Android 8.0 or later**. The app interface is currently in Simplified Chinese; the Chinese labels below help you find the controls.

1. Download the installer from the [website](https://l0x0hhh.github.io/JICUN/), or open **Assets** on [GitHub Releases](https://github.com/l0x0hhh/zongce/releases/latest) and choose `jicun-<version>.apk`. The `Source code` archives are not installers.
2. Open the APK. If prompted, allow your browser or file manager to install unknown apps, then complete installation. The setting name varies by phone.
3. For later updates, tap **检查更新** (Check for updates) on the **拍摄** (Capture) screen and follow the download and installation prompts.

**Install updates over the existing app to keep your records.** If installation fails, check the package source and version before trying anything else. Uninstalling the old app can erase your local materials. Compare download versions with the release marked **Latest** on GitHub Releases.

## What you can do

- **Save certificates as you receive them**: take a photo or select multiple images from your gallery. Attach several photos to one record.
- **Organise by category**: use 德育 (moral development), 智育 (intellectual development), 体育 (physical education), 美育 (aesthetic education), and 劳育 (labour education). Record the award name, date, level, grade or placement, personal role, issuer, and notes.
- **Find and complete records**: filter by category or show only records with missing details, then edit them at any time.
- **Review an academic year**: see your achievements, record count, and category coverage. Select multiple records for deletion when needed.
- **Prepare submission materials**: check records and photos before export, generate a ZIP organised by category, and get readable image names plus a filing checklist.
- **Use home-screen widgets**: start capture or photo selection with Quick Entry, or browse achievements and switch academic years with My Achievements.

## Getting started

### 1. Add a certificate

On **拍摄** (Capture), take a photo or tap **从相册选择** (Choose from gallery). Starting with version 1.6.0 for Android, Jicun reads the first photo on your device. The bundled Chinese text recognition model works offline from first use.

Review the suggested category, award name, date and optional details, then tap **保存** (Save). For a multi-page certificate, use **添加照片** (Add photos) to keep its pages together. Tap a thumbnail to switch the recognition source. **撤销** (Undo) removes suggestions. Saved values, manual edits and fields you cleared are protected. You can type while recognition runs. Jicun discards the raw transcript.

You can also enter the award level, grade or placement, your role, the issuer, and notes. Missing level, grade, or role details are marked **待补充** (Needs details), with a reminder before export.

> When the award date is unclear, a new record defaults to today. Check the actual award date before saving.

### 2. Find, edit, and review records

- **记录** (Records): filter by category or missing details. Tap a record to edit its information or add and remove photos.
- **成果** (Achievements): choose an academic year to review its records. Tap **选择** (Select) to select several records, or select all records in the displayed year for deletion.

Deleting records and their associated photos requires confirmation. There is no recycle bin. Back up your materials first.

### 3. Export and submit

1. Open **导出** (Export) and choose **目标评价学年** (Target academic year).
2. Tap **检查并导出** (Check and export). If required information or photos are missing, or a photo file cannot be found, fix the affected records on the Records screen first.
3. Review reminders about missing optional details or academic-year boundary dates. If reminders appear, tap **继续导出** (Continue export) when ready. Records from other academic years are excluded from this export.
4. Tap **分享材料包** (Share materials) and use the system share sheet to send the ZIP to your computer, a messaging app, or cloud storage. Confirm that it arrived and can be extracted.
5. Extract the ZIP, open `填报核对.txt` (filing checklist), and use the photos and checklist to submit each item to your school's system. Tick off items as you finish.

Jicun organises your materials; you still need to enter information and upload images to the school system yourself. Your school's current notices determine eligibility, categories, and file format and size requirements.

### 4. Back up and restore (Jicun 1.6.0 or later for Android)

1. Under **导出** (Export), open **备份与恢复** (Backup and restore) and choose **创建备份** (Create backup). Save the `.jicun` file outside the app. It includes records from all years, notes, text-only entries and one copy of each shared original photo.
2. On the receiving device, choose **从备份恢复** (Restore from backup). Review the counts before tapping **确认合并** (Confirm merge). Existing entries stay intact. Matching fields, photo contents, photo order and capture dates count as a match. Repeated copies are matched one for one. Changed versions become separate entries.
3. Verify the restored records before retiring your old phone. SHA-256 detects corruption. **Backups are unencrypted.** Restore only files you trust. App and widget settings are excluded.

Leave free space for temporary copies. A backup can contain up to 10,000 records, 30,000 photo references, 16 MiB of text and 8 GiB of originals, with a limit of 256 MiB per photo. Missing originals cause backup to fail.

## How academic years work

Records are assigned by **award date**, using **1 September through 31 August of the following year**. For example, dates from `2025-09-01` through `2026-08-31` belong to `2025-2026`.

The app reminds you to double-check awards dated 1 September or 31 August. If your school uses a different assessment period, confirm eligibility before submitting; the app's grouping does not override school rules.

## Inside an exported package

An example for the `2025-2026` academic year is shown below. **Actual archive, folder, and checklist names remain in Chinese.**

```text
综测证明材料_2025-2026学年.zip
├── 填报核对.txt
├── 德育/
├── 智育/
│   ├── 20251123_大学生数学竞赛_一等奖.jpg
│   └── 20251123_大学生数学竞赛_一等奖_2.jpg
├── 体育/
├── 美育/
└── 劳育/
```

- Each photo goes into the category chosen for its record. All five folders are included, even when empty.
- Image names follow `YYYYMMDD_award-name_grade.jpg`. The grade is omitted when empty, and additional photos receive a numeric suffix. Long names are shortened and unsuitable filename characters are replaced.
- Photos are exported as JPG, with compression targeting approximately **3.5 MB** per image. Export does not overwrite originals stored in the app. Check readability and your school's upload limits before submitting.
- `填报核对.txt` lists the award name, date, level, grade, role, issuer, photo paths, and a checkbox for each record. **Notes stay inside the app and are not included in filenames or the checklist.**

## Add home-screen widgets

Long-press an empty area of your home screen, open the widget picker, and find Jicun:

| Widget | How to use it |
| --- | --- |
| **暨存 · 快速录入** (Quick Entry) | Tap **拍照** (Camera) or **相册** (Gallery) to start adding materials. |
| **暨存 · 我的成果** (My Achievements) | Browse the selected academic year. Tap the year heading to choose another year, tap an achievement to open its record, or tap **查看全部** (View all) at the bottom to open that year's Achievements screen. |

Multiple My Achievements widgets can display different years. Scroll longer lists; if space is limited, resize the widget or open the app to view everything. Widget placement and appearance depend on your phone's launcher.

## Data and privacy

- **Local storage**: records and imported photo copies are stored in the app's private space. No account is required, and the app has no feature that uploads certificates to a server.
- Android handles capture and file selection without granting the app camera or storage permissions. The app checks for updates and downloads installers. Under [ML Kit's privacy terms](https://developers.google.com/ml-kit/terms), images and recognition results stay on the device. The SDK sends performance and usage metrics to Google.
- Cloud sync and Android automatic backup are disabled. Keep your originals and save backups outside the app. Choosing a cloud document provider gives that service the saved file.
- **Uninstalling and deleting**: uninstalling, clearing app data, deleting records, or removing photos affects local materials. Confirm that you have saved anything you need before proceeding.
- The submission ZIP contains photos and a checklist. Restoring original records requires a `.jicun` backup.

Before sharing materials or reporting a problem, check certificates, screenshots, and ZIP files for names, student IDs, and other personal information.

## Common questions

**Why does a saved record still say it needs details?**

Award level, grade, and personal role can be left blank initially, but the app reminds you to complete them. These reminders do not block export. Missing required information, missing photos, or unavailable photo files must be resolved first.

**Why is a record missing from my export?**

Check its award date and the selected academic year. Each export includes one academic year. Records from other years stay in the app and can be exported separately.

**Why am I asked to delete a whole academic year after sharing?**

After you return from the share sheet, the app asks whether to remove that year's records and associated photos. Choose **保留** (Keep) to leave them in place. **The prompt may also appear if you cancelled sharing**, so confirm that the ZIP has been saved elsewhere and works before choosing to delete anything.

**Does an update-check failure stop the app from working?**

Local capture, browsing, and export remain available. Retry later, or download a newer APK from the [website](https://l0x0hhh.github.io/JICUN/) or [GitHub Releases](https://github.com/l0x0hhh/zongce/releases/latest) and install it over the existing app.

## Feedback and project information

Report bugs or suggest features through [GitHub Issues](https://github.com/l0x0hhh/zongce/issues). Include your phone model, Android version, app version, steps to reproduce, and expected and actual results. Redact personal information from screenshots.

Jicun is an independent personal project, unaffiliated with any school or educational institution. It does not define any school's assessment rules.

The project is open source under the [MIT License](LICENSE). For source code and release details, see the [code structure](CODE_STRUCTURE.md) and [version history](VERSION_HISTORY.md).
